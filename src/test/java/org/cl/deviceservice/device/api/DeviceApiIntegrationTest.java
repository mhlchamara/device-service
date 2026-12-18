package org.cl.deviceservice.device.api;

import com.jayway.jsonpath.JsonPath;
import org.cl.deviceservice.TestcontainersConfiguration;
import org.cl.deviceservice.device.Device;
import org.cl.deviceservice.device.DeviceRepository;
import org.cl.deviceservice.device.DeviceState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class DeviceApiIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private DeviceRepository repository;

	@BeforeEach
	void cleanDatabase() {
		repository.deleteAll();
	}

	@Test
	void createPersistsDevice() throws Exception {
		MvcResult result = mockMvc.perform(post("/api/v1/devices")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"name": "Galaxy S26", "brand": "Samsung"}
								"""))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.state").value("AVAILABLE"))
				.andExpect(jsonPath("$.creationTime").isNotEmpty())
				.andReturn();

		UUID id = UUID.fromString(JsonPath.read(result.getResponse().getContentAsString(), "$.id"));

		Device stored = repository.findById(id).orElseThrow();
		assertThat(stored.getName()).isEqualTo("Galaxy S26");
		assertThat(stored.getBrand()).isEqualTo("Samsung");
		assertThat(stored.getState()).isEqualTo(DeviceState.AVAILABLE);
		assertThat(stored.getCreationTime()).isNotNull();
	}

	@Test
	void invalidRequestIsNotPersisted() throws Exception {
		mockMvc.perform(post("/api/v1/devices")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"name": "", "brand": "Samsung"}
								"""))
				.andExpect(status().isBadRequest());

		assertThat(repository.count()).isZero();
	}
}
