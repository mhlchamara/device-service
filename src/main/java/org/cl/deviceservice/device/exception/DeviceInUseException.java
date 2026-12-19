package org.cl.deviceservice.device.exception;

import java.util.UUID;

public class DeviceInUseException extends RuntimeException {

	public DeviceInUseException(UUID deviceId, String operation) {
		super("Device %s is in use; %s is not allowed".formatted(deviceId, operation));
	}
}
