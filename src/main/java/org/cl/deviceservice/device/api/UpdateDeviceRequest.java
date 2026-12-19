package org.cl.deviceservice.device.api;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Null;
import jakarta.validation.constraints.Size;
import org.cl.deviceservice.device.domain.Device;
import org.cl.deviceservice.device.domain.DeviceState;

import java.time.Instant;

@Schema(name = "UpdateDeviceRequest", description = "Full replacement of a device's updatable fields")
public record UpdateDeviceRequest(
		@Schema(description = "Device name; cannot change while the device is IN_USE", example = "iPhone 17 Pro",
				requiredMode = Schema.RequiredMode.REQUIRED)
		@NotBlank @Size(max = Device.NAME_MAX_LENGTH) String name,

		@Schema(description = "Device brand; cannot change while the device is IN_USE", example = "Apple",
				requiredMode = Schema.RequiredMode.REQUIRED)
		@NotBlank @Size(max = Device.BRAND_MAX_LENGTH) String brand,

		@Schema(description = "Device state", example = "IN_USE", requiredMode = Schema.RequiredMode.REQUIRED)
		@NotNull DeviceState state,

		@Schema(hidden = true)
		@Null(message = "cannot be updated") Instant creationTime
) {
}
