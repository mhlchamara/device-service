package org.cl.deviceservice.device.domain;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface DeviceRepository extends JpaRepository<Device, UUID> {

	Page<Device> findByBrandIgnoreCase(String brand, Pageable pageable);

	Page<Device> findByState(DeviceState state, Pageable pageable);

	Page<Device> findByBrandIgnoreCaseAndState(String brand, DeviceState state, Pageable pageable);
}
