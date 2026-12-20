package org.cl.deviceservice.device.api;

import com.jayway.jsonpath.JsonPath;
import org.cl.deviceservice.TestcontainersConfiguration;
import org.cl.deviceservice.device.domain.Device;
import org.cl.deviceservice.device.domain.DeviceRepository;
import org.cl.deviceservice.device.domain.DeviceState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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

	@Test
	void updateReplacesFieldsAndKeepsCreationTime() throws Exception {
		Device existing = repository.save(new Device("iPhone 17", "Apple", DeviceState.AVAILABLE));

		mockMvc.perform(put("/api/v1/devices/{id}", existing.getId())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"name": "iPhone 17 Pro", "brand": "Apple Inc.", "state": "IN_USE"}
								"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("iPhone 17 Pro"))
				.andExpect(jsonPath("$.state").value("IN_USE"));

		Device stored = repository.findById(existing.getId()).orElseThrow();
		assertThat(stored.getName()).isEqualTo("iPhone 17 Pro");
		assertThat(stored.getBrand()).isEqualTo("Apple Inc.");
		assertThat(stored.getState()).isEqualTo(DeviceState.IN_USE);
		assertThat(stored.getCreationTime()).isEqualTo(existing.getCreationTime());
		assertThat(stored.getVersion()).isEqualTo(existing.getVersion() + 1);
	}

	@Test
	void updateRejectsRenameOfDeviceInUse() throws Exception {
		Device inUse = repository.save(new Device("Pixel 10", "Google", DeviceState.IN_USE));

		mockMvc.perform(put("/api/v1/devices/{id}", inUse.getId())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"name": "Pixel 10 Pro", "brand": "Google", "state": "AVAILABLE"}
								"""))
				.andExpect(status().isConflict());

		Device stored = repository.findById(inUse.getId()).orElseThrow();
		assertThat(stored.getName()).isEqualTo("Pixel 10");
		assertThat(stored.getState()).isEqualTo(DeviceState.IN_USE);
	}

	@Test
	void updateAllowsStateChangeOfDeviceInUse() throws Exception {
		Device inUse = repository.save(new Device("Pixel 10", "Google", DeviceState.IN_USE));

		mockMvc.perform(put("/api/v1/devices/{id}", inUse.getId())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"name": "Pixel 10", "brand": "Google", "state": "AVAILABLE"}
								"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.state").value("AVAILABLE"));

		assertThat(repository.findById(inUse.getId()).orElseThrow().getState()).isEqualTo(DeviceState.AVAILABLE);
	}

	@Test
	void updateReturns404ForUnknownDevice() throws Exception {
		mockMvc.perform(put("/api/v1/devices/{id}", UUID.randomUUID())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"name": "iPhone 17", "brand": "Apple", "state": "AVAILABLE"}
								"""))
				.andExpect(status().isNotFound());
	}

	@Test
	void patchChangesOnlyProvidedFields() throws Exception {
		Device existing = repository.save(new Device("iPhone 17", "Apple", DeviceState.AVAILABLE));

		mockMvc.perform(patch("/api/v1/devices/{id}", existing.getId())
						.contentType("application/merge-patch+json")
						.content("""
								{"name": "iPhone 17 Pro"}
								"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("iPhone 17 Pro"))
				.andExpect(jsonPath("$.brand").value("Apple"))
				.andExpect(jsonPath("$.state").value("AVAILABLE"));

		Device stored = repository.findById(existing.getId()).orElseThrow();
		assertThat(stored.getName()).isEqualTo("iPhone 17 Pro");
		assertThat(stored.getBrand()).isEqualTo("Apple");
		assertThat(stored.getState()).isEqualTo(DeviceState.AVAILABLE);
		assertThat(stored.getCreationTime()).isEqualTo(existing.getCreationTime());
	}

	@Test
	void patchCanReleaseDeviceInUse() throws Exception {
		Device inUse = repository.save(new Device("Pixel 10", "Google", DeviceState.IN_USE));

		mockMvc.perform(patch("/api/v1/devices/{id}", inUse.getId())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"state": "AVAILABLE"}
								"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.state").value("AVAILABLE"));
	}

	@Test
	void patchRejectsRenameOfDeviceInUse() throws Exception {
		Device inUse = repository.save(new Device("Pixel 10", "Google", DeviceState.IN_USE));

		mockMvc.perform(patch("/api/v1/devices/{id}", inUse.getId())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"brand": "Alphabet"}
								"""))
				.andExpect(status().isConflict());

		assertThat(repository.findById(inUse.getId()).orElseThrow().getBrand()).isEqualTo("Google");
	}

	@Test
	void getReturnsStoredDevice() throws Exception {
		Device existing = repository.save(new Device("Galaxy S26", "Samsung", DeviceState.INACTIVE));

		mockMvc.perform(get("/api/v1/devices/{id}", existing.getId()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(existing.getId().toString()))
				.andExpect(jsonPath("$.name").value("Galaxy S26"))
				.andExpect(jsonPath("$.brand").value("Samsung"))
				.andExpect(jsonPath("$.state").value("INACTIVE"))
				.andExpect(jsonPath("$.creationTime").isNotEmpty());
	}

	@Test
	void getReturns404ForUnknownDevice() throws Exception {
		mockMvc.perform(get("/api/v1/devices/{id}", UUID.randomUUID()))
				.andExpect(status().isNotFound());
	}

	@Test
	void listReturnsDevicesPageByPage() throws Exception {
		repository.saveAll(List.of(
				new Device("Galaxy S26", "Samsung", DeviceState.AVAILABLE),
				new Device("Moto G", "Motorola", DeviceState.IN_USE),
				new Device("Pixel 10", "Google", DeviceState.INACTIVE)));

		mockMvc.perform(get("/api/v1/devices").param("size", "2").param("sort", "name,asc"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(2))
				.andExpect(jsonPath("$.content[0].name").value("Galaxy S26"))
				.andExpect(jsonPath("$.content[1].name").value("Moto G"))
				.andExpect(jsonPath("$.totalElements").value(3))
				.andExpect(jsonPath("$.totalPages").value(2));

		mockMvc.perform(get("/api/v1/devices").param("size", "2").param("page", "1").param("sort", "name,asc"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.content[0].name").value("Pixel 10"));
	}

	@Test
	void listReturnsEmptyPageWhenThereAreNoDevices() throws Exception {
		mockMvc.perform(get("/api/v1/devices"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content").isEmpty())
				.andExpect(jsonPath("$.totalElements").value(0));
	}

	@Test
	void listFiltersByBrandIgnoringCase() throws Exception {
		repository.saveAll(List.of(
				new Device("iPhone 17", "Apple", DeviceState.AVAILABLE),
				new Device("iPad Air", "APPLE", DeviceState.IN_USE),
				new Device("Pixel 10", "Google", DeviceState.AVAILABLE)));

		mockMvc.perform(get("/api/v1/devices").param("brand", "apple").param("sort", "name,asc"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalElements").value(2))
				.andExpect(jsonPath("$.content[*].brand", containsInAnyOrder("Apple", "APPLE")));
	}

	@Test
	void listReturnsEmptyPageForUnknownBrand() throws Exception {
		repository.save(new Device("Pixel 10", "Google", DeviceState.AVAILABLE));

		mockMvc.perform(get("/api/v1/devices").param("brand", "Nokia"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content").isEmpty())
				.andExpect(jsonPath("$.totalElements").value(0));
	}

	@Test
	void listFiltersByState() throws Exception {
		repository.saveAll(List.of(
				new Device("iPhone 17", "Apple", DeviceState.IN_USE),
				new Device("Pixel 10", "Google", DeviceState.IN_USE),
				new Device("Galaxy S26", "Samsung", DeviceState.AVAILABLE)));

		mockMvc.perform(get("/api/v1/devices").param("state", "IN_USE"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalElements").value(2))
				.andExpect(jsonPath("$.content[*].name", containsInAnyOrder("iPhone 17", "Pixel 10")));
	}

	@Test
	void listCombinesBrandAndStateFilters() throws Exception {
		repository.saveAll(List.of(
				new Device("iPhone 17", "Apple", DeviceState.IN_USE),
				new Device("iPad Air", "Apple", DeviceState.AVAILABLE),
				new Device("Pixel 10", "Google", DeviceState.IN_USE)));

		mockMvc.perform(get("/api/v1/devices").param("brand", "APPLE").param("state", "IN_USE"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalElements").value(1))
				.andExpect(jsonPath("$.content[0].name").value("iPhone 17"));
	}

	@Test
	void deleteRemovesDevice() throws Exception {
		Device available = repository.save(new Device("iPhone 17", "Apple", DeviceState.AVAILABLE));

		mockMvc.perform(delete("/api/v1/devices/{id}", available.getId()))
				.andExpect(status().isNoContent());

		assertThat(repository.existsById(available.getId())).isFalse();
		mockMvc.perform(get("/api/v1/devices/{id}", available.getId()))
				.andExpect(status().isNotFound());
	}

	@Test
	void deleteRejectsDeviceInUse() throws Exception {
		Device inUse = repository.save(new Device("Pixel 10", "Google", DeviceState.IN_USE));

		mockMvc.perform(delete("/api/v1/devices/{id}", inUse.getId()))
				.andExpect(status().isConflict());

		assertThat(repository.existsById(inUse.getId())).isTrue();
	}

	@Test
	void deleteSucceedsAfterReleasingDevice() throws Exception {
		Device inUse = repository.save(new Device("Pixel 10", "Google", DeviceState.IN_USE));

		mockMvc.perform(patch("/api/v1/devices/{id}", inUse.getId())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"state": "AVAILABLE"}
								"""))
				.andExpect(status().isOk());
		mockMvc.perform(delete("/api/v1/devices/{id}", inUse.getId()))
				.andExpect(status().isNoContent());

		assertThat(repository.existsById(inUse.getId())).isFalse();
	}

	@Test
	void deleteReturns404ForUnknownDevice() throws Exception {
		mockMvc.perform(delete("/api/v1/devices/{id}", UUID.randomUUID()))
				.andExpect(status().isNotFound());
	}
}
