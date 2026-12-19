package org.cl.deviceservice.device.api;

import io.swagger.v3.oas.annotations.media.Schema;
import org.cl.deviceservice.device.domain.Device;
import org.cl.deviceservice.device.domain.DeviceState;

import java.time.Instant;
import java.util.UUID;

@Schema(name = "Device", description = "A device resource")
public record DeviceResponse(
		@Schema(description = "Server-generated identifier", example = "3f1c2b8e-6a4d-4c1e-9f0a-1b2c3d4e5f60")
		UUID id,

		@Schema(description = "Device name", example = "iPhone 17")
		String name,

		@Schema(description = "Device brand", example = "Apple")
		String brand,

		@Schema(description = "Current state", example = "AVAILABLE")
		DeviceState state,

		@Schema(description = "Creation time (UTC); set once, never updated", example = "2026-12-18T10:15:30Z")
		Instant creationTime) {

	static DeviceResponse from(Device device) {
		return new DeviceResponse(
				device.getId(),
				device.getName(),
				device.getBrand(),
				device.getState(),
				device.getCreationTime());
	}
}
