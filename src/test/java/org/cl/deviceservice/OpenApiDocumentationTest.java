package org.cl.deviceservice;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class OpenApiDocumentationTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void exposesOpenApiSpecForDeviceEndpoints() throws Exception {
		mockMvc.perform(get("/v3/api-docs"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.info.title").value("Device Service API"))
				.andExpect(jsonPath("$.paths['/api/v1/devices'].post.responses['201']").exists())
				.andExpect(jsonPath("$.paths['/api/v1/devices'].post.responses['400']").exists())
				.andExpect(jsonPath("$.components.schemas.CreateDeviceRequest.required").isArray());
	}

	@Test
	void exposesSwaggerUi() throws Exception {
		mockMvc.perform(get("/swagger-ui/index.html"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("swagger")));
	}

	@Test
	@EnabledIfSystemProperty(named = "openapi.output", matches = ".+")
	void exportsOpenApiSpecToDocs() throws Exception {
		String yaml = mockMvc.perform(get("/v3/api-docs.yaml"))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

		Path output = Path.of(System.getProperty("openapi.output"));
		Files.createDirectories(output.getParent());
		Files.writeString(output, yaml, StandardCharsets.UTF_8);
	}
}
