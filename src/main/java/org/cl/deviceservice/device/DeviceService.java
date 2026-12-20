package org.cl.deviceservice.device;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cl.deviceservice.device.domain.Device;
import org.cl.deviceservice.device.domain.DeviceRepository;
import org.cl.deviceservice.device.domain.DeviceSpecifications;
import org.cl.deviceservice.device.domain.DeviceState;
import org.cl.deviceservice.device.exception.DeviceNotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DeviceService {

	static final DeviceState DEFAULT_STATE = DeviceState.AVAILABLE;

	private final DeviceRepository repository;

	public Device get(UUID id) {
		return getById(id);
	}

	public Page<Device> list(String brand, DeviceState state, Pageable pageable) {
		return repository.findAll(DeviceSpecifications.matching(brand, state), pageable);
	}

	@Transactional
	public Device create(String name, String brand, DeviceState state) {
		Device device = repository.save(new Device(name, brand, state != null ? state : DEFAULT_STATE));
		log.info("Created device id={} brand='{}' state={}", device.getId(), device.getBrand(), device.getState());
		return device;
	}

	@Transactional
	public Device update(UUID id, String name, String brand, DeviceState state) {
		Device device = getById(id);
		device.update(name, brand, state);
		log.info("Updated device id={} state={}", device.getId(), device.getState());
		return device;
	}

	@Transactional
	public void delete(UUID id) {
		Device device = getById(id);
		device.assertDeletable();
		repository.delete(device);
		log.info("Deleted device id={}", id);
	}

	private Device getById(UUID id) {
		return repository.findById(id).orElseThrow(() -> new DeviceNotFoundException(id));
	}
}
