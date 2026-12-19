package org.cl.deviceservice.device.api;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.cl.deviceservice.device.DeviceService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping(DeviceController.BASE_PATH)
@RequiredArgsConstructor
class DeviceController implements DeviceApi {

	static final String BASE_PATH = "/api/v1/devices";
	static final String MERGE_PATCH_JSON = "application/merge-patch+json";

	private final DeviceService deviceService;

	@Override
	@GetMapping("/{id}")
	public DeviceResponse get(@PathVariable UUID id) {
		return DeviceResponse.from(deviceService.get(id));
	}

	@Override
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public DeviceResponse create(@Valid @RequestBody CreateDeviceRequest request) {
		return DeviceResponse.from(deviceService.create(request.name(), request.brand(), request.state()));
	}

	@Override
	@PutMapping("/{id}")
	public DeviceResponse update(@PathVariable UUID id, @Valid @RequestBody UpdateDeviceRequest request) {
		return DeviceResponse.from(deviceService.update(id, request.name(), request.brand(), request.state()));
	}

	@Override
	@PatchMapping(path = "/{id}", consumes = {MediaType.APPLICATION_JSON_VALUE, MERGE_PATCH_JSON})
	public DeviceResponse patch(@PathVariable UUID id, @Valid @RequestBody PatchDeviceRequest request) {
		return DeviceResponse.from(deviceService.update(id, request.getName(), request.getBrand(), request.getState()));
	}
}
