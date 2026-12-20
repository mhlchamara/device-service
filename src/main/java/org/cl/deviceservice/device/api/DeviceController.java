package org.cl.deviceservice.device.api;

import lombok.RequiredArgsConstructor;
import org.cl.deviceservice.common.api.PageResponse;
import org.cl.deviceservice.device.DeviceService;
import org.cl.deviceservice.device.domain.DeviceState;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.SortDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping(DeviceController.BASE_PATH)
@RequiredArgsConstructor
class DeviceController implements DeviceApi {

	static final String BASE_PATH = "/api/v1/devices";
	static final String MERGE_PATCH_JSON = "application/merge-patch+json";
	static final Set<String> SORTABLE_FIELDS = Set.of("name", "brand", "state", "creationTime");

	private final DeviceService deviceService;

	@Override
	@GetMapping
	public PageResponse<DeviceResponse> list(
			@RequestParam(required = false) String brand,
			@RequestParam(required = false) DeviceState state,
			@ParameterObject @SortDefault(sort = "creationTime", direction = Sort.Direction.DESC) Pageable pageable) {
		requireSortableFields(pageable.getSort());
		return PageResponse.from(deviceService.list(brand, state, pageable), DeviceResponse::from);
	}

	@Override
	@GetMapping("/{id}")
	public DeviceResponse get(@PathVariable UUID id) {
		return DeviceResponse.from(deviceService.get(id));
	}

	@Override
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public DeviceResponse create(@RequestBody CreateDeviceRequest request) {
		return DeviceResponse.from(deviceService.create(request.name(), request.brand(), request.state()));
	}

	@Override
	@PutMapping("/{id}")
	public DeviceResponse update(@PathVariable UUID id, @RequestBody UpdateDeviceRequest request) {
		return DeviceResponse.from(deviceService.update(id, request.name(), request.brand(), request.state()));
	}

	@Override
	@PatchMapping(path = "/{id}", consumes = {MediaType.APPLICATION_JSON_VALUE, MERGE_PATCH_JSON})
	public DeviceResponse patch(@PathVariable UUID id, @RequestBody PatchDeviceRequest request) {
		return DeviceResponse.from(deviceService.update(id, request.getName(), request.getBrand(), request.getState()));
	}

	@Override
	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@PathVariable UUID id) {
		deviceService.delete(id);
	}

	private static void requireSortableFields(Sort sort) {
		for (Sort.Order order : sort) {
			if (!SORTABLE_FIELDS.contains(order.getProperty())) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
						"Cannot sort by '%s'; allowed fields: name, brand, state, creationTime".formatted(order.getProperty()));
			}
		}
	}
}
