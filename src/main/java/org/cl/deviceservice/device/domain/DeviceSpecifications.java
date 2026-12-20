package org.cl.deviceservice.device.domain;

import org.springframework.data.jpa.domain.Specification;

public final class DeviceSpecifications {

	private DeviceSpecifications() {
	}

	public static Specification<Device> matching(String brand, DeviceState state) {
		Specification<Device> specification = Specification.unrestricted();
		if (brand != null) {
			specification = specification.and(hasBrandIgnoringCase(brand));
		}
		if (state != null) {
			specification = specification.and(hasState(state));
		}
		return specification;
	}

	public static Specification<Device> hasBrandIgnoringCase(String brand) {
		return (root, query, cb) -> cb.equal(cb.lower(root.get("brand")), cb.lower(cb.literal(brand)));
	}

	public static Specification<Device> hasState(DeviceState state) {
		return (root, query, cb) -> cb.equal(root.get("state"), state);
	}
}
