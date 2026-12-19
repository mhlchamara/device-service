package org.cl.deviceservice.device.api;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.cl.deviceservice.device.domain.Device;
import org.cl.deviceservice.device.domain.DeviceState;

@Schema(name = "CreateDeviceRequest", description = "Data for a new device")
public record CreateDeviceRequest(
		@Schema(description = "Device name", example = "iPhone 17", requiredMode = Schema.RequiredMode.REQUIRED)
		@NotBlank @Size(max = Device.NAME_MAX_LENGTH) String name,

		@Schema(description = "Device brand", example = "Apple", requiredMode = Schema.RequiredMode.REQUIRED)
		@NotBlank @Size(max = Device.BRAND_MAX_LENGTH) String brand,

		@Schema(description = "Initial state; defaults to AVAILABLE when omitted", example = "AVAILABLE")
		DeviceState state
) {
}
