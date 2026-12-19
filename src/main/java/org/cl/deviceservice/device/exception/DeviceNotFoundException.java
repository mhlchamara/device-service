package org.cl.deviceservice.device.exception;

import java.util.UUID;

public class DeviceNotFoundException extends RuntimeException {

	public DeviceNotFoundException(UUID deviceId) {
		super("Device %s not found".formatted(deviceId));
	}
}
