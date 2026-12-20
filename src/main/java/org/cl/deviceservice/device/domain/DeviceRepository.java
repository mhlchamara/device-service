package org.cl.deviceservice.device.domain;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

public interface DeviceRepository extends JpaRepository<Device, UUID> {

	@Query("select d from Device d where lower(d.brand) = lower(:brand)")
	Page<Device> findByBrandIgnoreCase(@Param("brand") String brand, Pageable pageable);

	Page<Device> findByState(DeviceState state, Pageable pageable);

	Page<Device> findByBrandIgnoreCaseAndState(String brand, DeviceState state, Pageable pageable);
}
