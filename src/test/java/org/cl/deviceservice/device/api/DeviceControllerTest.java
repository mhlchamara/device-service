package org.cl.deviceservice.device.api;

import org.cl.deviceservice.device.DeviceService;
import org.cl.deviceservice.device.domain.Device;
import org.cl.deviceservice.device.domain.DeviceState;
import org.cl.deviceservice.device.exception.DeviceInUseException;
import org.cl.deviceservice.device.exception.DeviceNotFoundException;
import org.cl.deviceservice.device.exception.InvalidDeviceException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.data.autoconfigure.web.DataWebAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DeviceController.class)
@ImportAutoConfiguration(DataWebAutoConfiguration.class)
class DeviceControllerTest {

	private static final UUID ID = UUID.fromString("3f1c2b8e-6a4d-4c1e-9f0a-1b2c3d4e5f60");
	private static final int DEFAULT_PAGE_SIZE = 20;
	private static final int MAX_PAGE_SIZE = 100;
	private static final Instant CREATED_AT = Instant.parse("2026-12-18T10:15:30Z");

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private DeviceService deviceService;

	@Test
	void listReturnsPageOfDevices() throws Exception {
		when(deviceService.list(any(), any(), any(Pageable.class))).thenReturn(new PageImpl<>(
				List.of(persisted("iPhone 17", "Apple", DeviceState.AVAILABLE)), PageRequest.of(0, 20), 1));

		mockMvc.perform(get("/api/v1/devices"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.content[0].id").value(ID.toString()))
				.andExpect(jsonPath("$.content[0].name").value("iPhone 17"))
				.andExpect(jsonPath("$.page").value(0))
				.andExpect(jsonPath("$.size").value(20))
				.andExpect(jsonPath("$.totalElements").value(1))
				.andExpect(jsonPath("$.totalPages").value(1));
	}

	@Test
	void listUsesDefaultPageSizeAndNewestFirst() throws Exception {
		when(deviceService.list(any(), any(), any(Pageable.class))).thenReturn(Page.empty());

		mockMvc.perform(get("/api/v1/devices")).andExpect(status().isOk());

		Pageable pageable = capturePageable();
		assertThat(pageable.getPageNumber()).isZero();
		assertThat(pageable.getPageSize()).isEqualTo(DEFAULT_PAGE_SIZE);
		assertThat(pageable.getSort()).isEqualTo(Sort.by(Sort.Direction.DESC, "creationTime"));
	}

	@Test
	void listPassesRequestedPageSizeAndSort() throws Exception {
		when(deviceService.list(any(), any(), any(Pageable.class))).thenReturn(Page.empty());

		mockMvc.perform(get("/api/v1/devices").param("page", "2").param("size", "5").param("sort", "name,asc"))
				.andExpect(status().isOk());

		Pageable pageable = capturePageable();
		assertThat(pageable.getPageNumber()).isEqualTo(2);
		assertThat(pageable.getPageSize()).isEqualTo(5);
		assertThat(pageable.getSort()).isEqualTo(Sort.by(Sort.Direction.ASC, "name"));
	}

	@Test
	void listCapsPageSize() throws Exception {
		when(deviceService.list(any(), any(), any(Pageable.class))).thenReturn(Page.empty());

		mockMvc.perform(get("/api/v1/devices").param("size", "1000")).andExpect(status().isOk());

		assertThat(capturePageable().getPageSize()).isEqualTo(MAX_PAGE_SIZE);
	}

	@Test
	void listPassesNoBrandWhenNotFiltering() throws Exception {
		when(deviceService.list(any(), any(), any(Pageable.class))).thenReturn(Page.empty());

		mockMvc.perform(get("/api/v1/devices")).andExpect(status().isOk());

		verify(deviceService).list(isNull(), isNull(), any(Pageable.class));
	}

	@Test
	void listFiltersByBrand() throws Exception {
		when(deviceService.list(eq("Apple"), isNull(), any(Pageable.class))).thenReturn(new PageImpl<>(
				List.of(persisted("iPhone 17", "Apple", DeviceState.AVAILABLE)), PageRequest.of(0, 20), 1));

		mockMvc.perform(get("/api/v1/devices").param("brand", "Apple"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content[0].brand").value("Apple"))
				.andExpect(jsonPath("$.totalElements").value(1));
	}

	@Test
	void listRejectsBlankBrand() throws Exception {
		mockMvc.perform(get("/api/v1/devices").param("brand", "   "))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.title").value("Validation failed"))
				.andExpect(jsonPath("$.errors.brand").value("must not be blank"));

		verifyNoInteractions(deviceService);
	}

	@Test
	void listRejectsTooLongBrand() throws Exception {
		mockMvc.perform(get("/api/v1/devices").param("brand", "x".repeat(Device.BRAND_MAX_LENGTH + 1)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.brand").exists());

		verifyNoInteractions(deviceService);
	}

	@Test
	void listFiltersByState() throws Exception {
		when(deviceService.list(isNull(), eq(DeviceState.IN_USE), any(Pageable.class))).thenReturn(new PageImpl<>(
				List.of(persisted("iPhone 17", "Apple", DeviceState.IN_USE)), PageRequest.of(0, 20), 1));

		mockMvc.perform(get("/api/v1/devices").param("state", "IN_USE"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content[0].state").value("IN_USE"))
				.andExpect(jsonPath("$.totalElements").value(1));
	}

	@Test
	void listFiltersByBrandAndState() throws Exception {
		when(deviceService.list(any(), any(), any(Pageable.class))).thenReturn(Page.empty());

		mockMvc.perform(get("/api/v1/devices").param("brand", "Apple").param("state", "INACTIVE"))
				.andExpect(status().isOk());

		verify(deviceService).list(eq("Apple"), eq(DeviceState.INACTIVE), any(Pageable.class));
	}

	@Test
	void listRejectsUnknownState() throws Exception {
		mockMvc.perform(get("/api/v1/devices").param("state", "BROKEN"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.title").value("Validation failed"))
				.andExpect(jsonPath("$.errors.state").value("must be one of AVAILABLE, IN_USE, INACTIVE"));

		verifyNoInteractions(deviceService);
	}

	@Test
	void listRejectsUnsupportedSortField() throws Exception {
		mockMvc.perform(get("/api/v1/devices").param("sort", "version,desc"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(
						"Cannot sort by 'version'; allowed fields: name, brand, state, creationTime"));

		verifyNoInteractions(deviceService);
	}

	@Test
	void getReturns200WithDevice() throws Exception {
		when(deviceService.get(ID)).thenReturn(persisted("iPhone 17", "Apple", DeviceState.IN_USE));

		mockMvc.perform(get("/api/v1/devices/{id}", ID))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(ID.toString()))
				.andExpect(jsonPath("$.name").value("iPhone 17"))
				.andExpect(jsonPath("$.brand").value("Apple"))
				.andExpect(jsonPath("$.state").value("IN_USE"))
				.andExpect(jsonPath("$.creationTime").value("2026-12-18T10:15:30Z"));
	}

	@Test
	void getReturns404WhenDeviceDoesNotExist() throws Exception {
		when(deviceService.get(ID)).thenThrow(new DeviceNotFoundException(ID));

		mockMvc.perform(get("/api/v1/devices/{id}", ID))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.title").value("Device not found"))
				.andExpect(jsonPath("$.detail").value("Device " + ID + " not found"));
	}

	@Test
	void getRejectsInvalidId() throws Exception {
		mockMvc.perform(get("/api/v1/devices/{id}", "not-a-uuid"))
				.andExpect(status().isBadRequest());

		verifyNoInteractions(deviceService);
	}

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
				.thenThrow(new InvalidDeviceException("name must not be blank"));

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

	@Test
	void updateReturns200WithUpdatedDevice() throws Exception {
		when(deviceService.update(ID, "iPhone 17 Pro", "Apple", DeviceState.IN_USE))
				.thenReturn(persisted("iPhone 17 Pro", "Apple", DeviceState.IN_USE));

		putDevice(ID.toString(), """
				{"name": "iPhone 17 Pro", "brand": "Apple", "state": "IN_USE"}
				""")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(ID.toString()))
				.andExpect(jsonPath("$.name").value("iPhone 17 Pro"))
				.andExpect(jsonPath("$.state").value("IN_USE"))
				.andExpect(jsonPath("$.creationTime").value("2026-12-18T10:15:30Z"));
	}

	@Test
	void updateRequiresAllFields() throws Exception {
		putDevice(ID.toString(), """
				{"name": "iPhone 17 Pro"}
				""")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.brand").exists())
				.andExpect(jsonPath("$.errors.state").exists());

		verifyNoInteractions(deviceService);
	}

	@Test
	void updateRejectsCreationTime() throws Exception {
		putDevice(ID.toString(), """
				{"name": "iPhone 17", "brand": "Apple", "state": "AVAILABLE", "creationTime": "2020-01-01T00:00:00Z"}
				""")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.creationTime").value("cannot be updated"));

		verifyNoInteractions(deviceService);
	}

	@Test
	void updateRejectsInvalidId() throws Exception {
		putDevice("not-a-uuid", """
				{"name": "iPhone 17", "brand": "Apple", "state": "AVAILABLE"}
				""")
				.andExpect(status().isBadRequest());

		verifyNoInteractions(deviceService);
	}

	@Test
	void updateReturns404WhenDeviceDoesNotExist() throws Exception {
		when(deviceService.update(any(), anyString(), anyString(), any()))
				.thenThrow(new DeviceNotFoundException(ID));

		putDevice(ID.toString(), """
				{"name": "iPhone 17", "brand": "Apple", "state": "AVAILABLE"}
				""")
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.title").value("Device not found"));
	}

	@Test
	void updateReturns409WhenDeviceIsInUse() throws Exception {
		when(deviceService.update(any(), anyString(), anyString(), any()))
				.thenThrow(new DeviceInUseException(ID, "changing name or brand"));

		putDevice(ID.toString(), """
				{"name": "Renamed", "brand": "Apple", "state": "IN_USE"}
				""")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.title").value("Device is in use"));
	}

	@Test
	void updateReturns409OnConcurrentModification() throws Exception {
		when(deviceService.update(any(), anyString(), anyString(), any()))
				.thenThrow(new ObjectOptimisticLockingFailureException(Device.class, ID));

		putDevice(ID.toString(), """
				{"name": "iPhone 17", "brand": "Apple", "state": "AVAILABLE"}
				""")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.title").value("Concurrent modification"));
	}

	@Test
	void patchPassesOnlyProvidedFieldsToService() throws Exception {
		when(deviceService.update(ID, null, null, DeviceState.INACTIVE))
				.thenReturn(persisted("iPhone 17", "Apple", DeviceState.INACTIVE));

		patchDevice(MediaType.APPLICATION_JSON, """
				{"state": "INACTIVE"}
				""")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("iPhone 17"))
				.andExpect(jsonPath("$.state").value("INACTIVE"));
	}

	@Test
	void patchAcceptsMergePatchContentType() throws Exception {
		when(deviceService.update(ID, "iPhone 17 Pro", null, null))
				.thenReturn(persisted("iPhone 17 Pro", "Apple", DeviceState.AVAILABLE));

		patchDevice(MediaType.valueOf("application/merge-patch+json"), """
				{"name": "iPhone 17 Pro"}
				""")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("iPhone 17 Pro"));
	}

	@Test
	void patchWithEmptyBodyLeavesDeviceUnchanged() throws Exception {
		when(deviceService.update(ID, null, null, null))
				.thenReturn(persisted("iPhone 17", "Apple", DeviceState.AVAILABLE));

		patchDevice(MediaType.APPLICATION_JSON, "{}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("iPhone 17"));
	}

	@Test
	void patchRejectsBlankValues() throws Exception {
		patchDevice(MediaType.APPLICATION_JSON, """
				{"name": "  ", "brand": ""}
				""")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.name").value("must not be blank"))
				.andExpect(jsonPath("$.errors.brand").value("must not be blank"));

		verifyNoInteractions(deviceService);
	}

	@Test
	void patchRejectsExplicitNull() throws Exception {
		patchDevice(MediaType.APPLICATION_JSON, """
				{"name": null}
				""")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.title").value("Validation failed"))
				.andExpect(jsonPath("$.errors.name").value("must not be null"));

		verifyNoInteractions(deviceService);
	}

	@Test
	void patchRejectsExplicitNullState() throws Exception {
		patchDevice(MediaType.APPLICATION_JSON, """
				{"state": null}
				""")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.state").value("must not be null"));

		verifyNoInteractions(deviceService);
	}

	@Test
	void patchRejectsTooLongBrand() throws Exception {
		patchDevice(MediaType.APPLICATION_JSON, """
				{"brand": "%s"}
				""".formatted("x".repeat(Device.BRAND_MAX_LENGTH + 1)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.brand").exists());

		verifyNoInteractions(deviceService);
	}

	@Test
	void patchRejectsCreationTime() throws Exception {
		patchDevice(MediaType.APPLICATION_JSON, """
				{"creationTime": "2020-01-01T00:00:00Z"}
				""")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.creationTime").value("cannot be updated"));

		verifyNoInteractions(deviceService);
	}

	@Test
	void patchRejectsUnsupportedContentType() throws Exception {
		patchDevice(MediaType.TEXT_PLAIN, "state=INACTIVE")
				.andExpect(status().isUnsupportedMediaType());

		verifyNoInteractions(deviceService);
	}

	@Test
	void patchReturns404WhenDeviceDoesNotExist() throws Exception {
		when(deviceService.update(any(), isNull(), isNull(), any()))
				.thenThrow(new DeviceNotFoundException(ID));

		patchDevice(MediaType.APPLICATION_JSON, """
				{"state": "INACTIVE"}
				""")
				.andExpect(status().isNotFound());
	}

	@Test
	void patchReturns409WhenRenamingDeviceInUse() throws Exception {
		when(deviceService.update(any(), anyString(), isNull(), isNull()))
				.thenThrow(new DeviceInUseException(ID, "changing name or brand"));

		patchDevice(MediaType.APPLICATION_JSON, """
				{"name": "Renamed"}
				""")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.title").value("Device is in use"));
	}

	@Test
	void deleteReturns204() throws Exception {
		mockMvc.perform(delete("/api/v1/devices/{id}", ID))
				.andExpect(status().isNoContent())
				.andExpect(content().string(""));

		verify(deviceService).delete(ID);
	}

	@Test
	void deleteReturns404WhenDeviceDoesNotExist() throws Exception {
		doThrow(new DeviceNotFoundException(ID)).when(deviceService).delete(ID);

		mockMvc.perform(delete("/api/v1/devices/{id}", ID))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.title").value("Device not found"));
	}

	@Test
	void deleteReturns409WhenDeviceIsInUse() throws Exception {
		doThrow(new DeviceInUseException(ID, "deletion")).when(deviceService).delete(ID);

		mockMvc.perform(delete("/api/v1/devices/{id}", ID))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.title").value("Device is in use"))
				.andExpect(jsonPath("$.detail").value("Device " + ID + " is in use; deletion is not allowed"));
	}

	@Test
	void deleteRejectsInvalidId() throws Exception {
		mockMvc.perform(delete("/api/v1/devices/{id}", "not-a-uuid"))
				.andExpect(status().isBadRequest());

		verifyNoInteractions(deviceService);
	}

	private Pageable capturePageable() {
		ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
		verify(deviceService).list(any(), any(), captor.capture());
		return captor.getValue();
	}

	private ResultActions patchDevice(MediaType contentType, String json) throws Exception {
		return mockMvc.perform(patch("/api/v1/devices/{id}", ID)
				.contentType(contentType)
				.content(json));
	}

	private ResultActions putDevice(String id, String json) throws Exception {
		return mockMvc.perform(put("/api/v1/devices/{id}", id)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json));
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
