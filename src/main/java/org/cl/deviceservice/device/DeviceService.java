package org.cl.deviceservice.device;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DeviceService {

	static final DeviceState DEFAULT_STATE = DeviceState.AVAILABLE;

	private final DeviceRepository repository;

	@Transactional
	public Device create(String name, String brand, DeviceState state) {
		Device device = repository.save(new Device(name, brand, state != null ? state : DEFAULT_STATE));
		log.info("Created device id={} brand='{}' state={}", device.getId(), device.getBrand(), device.getState());
		return device;
	}
}
