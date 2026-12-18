package org.cl.deviceservice.device.api;

import org.cl.deviceservice.device.Device;
import org.cl.deviceservice.device.DeviceService;
import org.cl.deviceservice.device.DeviceState;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DeviceController.class)
class DeviceControllerTest {

	private static final UUID ID = UUID.fromString("3f1c2b8e-6a4d-4c1e-9f0a-1b2c3d4e5f60");
	private static final Instant CREATED_AT = Instant.parse("2026-12-18T10:15:30Z");

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private DeviceService deviceService;

	@Test
	void createReturns201WithBody() throws Exception {
		when(deviceService.create("iPhone 17", "Apple", DeviceState.IN_USE))
				.thenReturn(persisted("iPhone 17", "Apple", DeviceState.IN_USE));

		postDevice("""
				{"name": "iPhone 17", "brand": "Apple", "state": "IN_USE"}
				""")
				.andExpect(status().isCreated())
				.andExpect(header().doesNotExist("Location"))
				.andExpect(jsonPath("$.id").value(ID.toString()))
				.andExpect(jsonPath("$.name").value("iPhone 17"))
				.andExpect(jsonPath("$.brand").value("Apple"))
				.andExpect(jsonPath("$.state").value("IN_USE"))
				.andExpect(jsonPath("$.creationTime").value("2026-12-18T10:15:30Z"))
				.andExpect(jsonPath("$.version").doesNotExist());
	}

	@Test
	void createPassesNullStateToServiceWhenOmitted() throws Exception {
		when(deviceService.create("Pixel 10", "Google", null))
				.thenReturn(persisted("Pixel 10", "Google", DeviceState.AVAILABLE));

		postDevice("""
				{"name": "Pixel 10", "brand": "Google"}
				""")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.state").value("AVAILABLE"));
	}

	@Test
	void createRejectsMissingAndBlankFields() throws Exception {
		postDevice("""
				{"brand": "  "}
				""")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.title").value("Validation failed"))
				.andExpect(jsonPath("$.errors.name").exists())
				.andExpect(jsonPath("$.errors.brand").exists());

		verifyNoInteractions(deviceService);
	}

	@Test
	void createRejectsTooLongName() throws Exception {
		postDevice("""
				{"name": "%s", "brand": "Apple"}
				""".formatted("x".repeat(Device.NAME_MAX_LENGTH + 1)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.name").exists());

		verifyNoInteractions(deviceService);
	}

	@Test
	void createRejectsUnknownState() throws Exception {
		postDevice("""
				{"name": "iPhone 17", "brand": "Apple", "state": "BROKEN"}
				""")
				.andExpect(status().isBadRequest());

		verifyNoInteractions(deviceService);
	}

	@Test
	void createRejectsMalformedJson() throws Exception {
		postDevice("{\"name\": ")
				.andExpect(status().isBadRequest());

		verifyNoInteractions(deviceService);
	}

	@Test
	void createMapsDomainValidationErrorTo400() throws Exception {
		when(deviceService.create(anyString(), anyString(), any()))
				.thenThrow(new IllegalArgumentException("name must not be blank"));

		postDevice("""
				{"name": "iPhone 17", "brand": "Apple"}
				""")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value("name must not be blank"));
	}

	@Test
	void createMapsUnexpectedErrorTo500WithoutLeakingDetails() throws Exception {
		when(deviceService.create(anyString(), anyString(), any()))
				.thenThrow(new IllegalStateException("connection pool exhausted"));

		postDevice("""
				{"name": "iPhone 17", "brand": "Apple"}
				""")
				.andExpect(status().isInternalServerError())
				.andExpect(jsonPath("$.title").value("Internal server error"))
				.andExpect(jsonPath("$.detail").value("An unexpected error occurred"));
	}

	private ResultActions postDevice(String json) throws Exception {
		return mockMvc.perform(post("/api/v1/devices")
				.contentType(MediaType.APPLICATION_JSON)
				.content(json));
	}

	private static Device persisted(String name, String brand, DeviceState state) {
		Device device = new Device(name, brand, state);
		ReflectionTestUtils.setField(device, "id", ID);
		ReflectionTestUtils.setField(device, "creationTime", CREATED_AT);
		return device;
	}
}
