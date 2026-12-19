package org.cl.deviceservice.device.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;
import org.cl.deviceservice.device.exception.DeviceInUseException;
import org.cl.deviceservice.device.exception.InvalidDeviceException;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Entity
@Table(name = "devices")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@ToString
public class Device {

	public static final int NAME_MAX_LENGTH = 100;
	public static final int BRAND_MAX_LENGTH = 100;

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@Column(name = "name", nullable = false, length = NAME_MAX_LENGTH)
	private String name;

	@Column(name = "brand", nullable = false, length = BRAND_MAX_LENGTH)
	private String brand;

	@Enumerated(EnumType.STRING)
	@Column(name = "state", nullable = false, length = 20)
	private DeviceState state;

	@Column(name = "creation_time", nullable = false, updatable = false)
	private Instant creationTime;

	@Version
	@Column(name = "version", nullable = false)
	private long version;

	public Device(String name, String brand, DeviceState state) {
		this.name = requireText(name, "name");
		this.brand = requireText(brand, "brand");
		this.state = requireState(state);
	}

	@PrePersist
	void onCreate() {
		if (creationTime == null) {
			creationTime = Instant.now().truncatedTo(ChronoUnit.MICROS);
		}
	}

	public void update(String newName, String newBrand, DeviceState newState) {
		boolean nameChanges = newName != null && !newName.equals(name);
		boolean brandChanges = newBrand != null && !newBrand.equals(brand);

		if ((nameChanges || brandChanges) && isInUse()) {
			throw new DeviceInUseException(id, "changing name or brand");
		}
		if (nameChanges) {
			name = requireText(newName, "name");
		}
		if (brandChanges) {
			brand = requireText(newBrand, "brand");
		}
		if (newState != null) {
			state = newState;
		}
	}

	public void assertDeletable() {
		if (isInUse()) {
			throw new DeviceInUseException(id, "deletion");
		}
	}

	public boolean isInUse() {
		return state == DeviceState.IN_USE;
	}

	private static String requireText(String value, String field) {
		if (value == null || value.isBlank()) {
			throw new InvalidDeviceException(field + " must not be blank");
		}
		return value;
	}

	private static DeviceState requireState(DeviceState value) {
		if (value == null) {
			throw new InvalidDeviceException("state must not be null");
		}
		return value;
	}
}
