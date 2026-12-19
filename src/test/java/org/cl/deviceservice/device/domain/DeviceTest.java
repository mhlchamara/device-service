package org.cl.deviceservice.device.domain;

import org.cl.deviceservice.device.exception.DeviceInUseException;
import org.cl.deviceservice.device.exception.InvalidDeviceException;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DeviceTest {

	@Nested
	class Creation {

		@Test
		void createsDeviceWithGivenValues() {
			Device device = new Device("iPhone 17", "Apple", DeviceState.AVAILABLE);

			assertThat(device.getName()).isEqualTo("iPhone 17");
			assertThat(device.getBrand()).isEqualTo("Apple");
			assertThat(device.getState()).isEqualTo(DeviceState.AVAILABLE);
			assertThat(device.getCreationTime()).as("set on persist").isNull();
		}

		@ParameterizedTest
		@NullAndEmptySource
		@ValueSource(strings = "   ")
		void rejectsBlankName(String name) {
			assertThatThrownBy(() -> new Device(name, "Apple", DeviceState.AVAILABLE))
					.isInstanceOf(InvalidDeviceException.class);
		}

		@ParameterizedTest
		@NullAndEmptySource
		@ValueSource(strings = "   ")
		void rejectsBlankBrand(String brand) {
			assertThatThrownBy(() -> new Device("iPhone", brand, DeviceState.AVAILABLE))
					.isInstanceOf(InvalidDeviceException.class);
		}

		@Test
		void rejectsNullState() {
			assertThatThrownBy(() -> new Device("iPhone", "Apple", null))
					.isInstanceOf(InvalidDeviceException.class);
		}

		@Test
		void creationTimeIsSetOnceOnPersist() {
			Device device = new Device("iPhone", "Apple", DeviceState.AVAILABLE);
			device.onCreate();
			var first = device.getCreationTime();

			device.onCreate();

			assertThat(first).isNotNull();
			assertThat(device.getCreationTime()).isEqualTo(first);
		}
	}

	@Nested
	class Update {

		@ParameterizedTest
		@EnumSource(value = DeviceState.class, names = {"AVAILABLE", "INACTIVE"})
		void updatesAllFieldsWhenNotInUse(DeviceState state) {
			Device device = new Device("Pixel 9", "Google", state);

			device.update("Pixel 10", "Alphabet", DeviceState.IN_USE);

			assertThat(device.getName()).isEqualTo("Pixel 10");
			assertThat(device.getBrand()).isEqualTo("Alphabet");
			assertThat(device.getState()).isEqualTo(DeviceState.IN_USE);
		}

		@Test
		void nullArgumentsLeaveFieldsUnchanged() {
			Device device = new Device("Pixel 9", "Google", DeviceState.AVAILABLE);

			device.update(null, null, DeviceState.INACTIVE);

			assertThat(device.getName()).isEqualTo("Pixel 9");
			assertThat(device.getBrand()).isEqualTo("Google");
			assertThat(device.getState()).isEqualTo(DeviceState.INACTIVE);
		}

		@Test
		void rejectsNameChangeWhenInUse() {
			Device device = new Device("Pixel 9", "Google", DeviceState.IN_USE);

			assertThatThrownBy(() -> device.update("Pixel 10", null, null))
					.isInstanceOf(DeviceInUseException.class);
			assertThat(device.getName()).isEqualTo("Pixel 9");
		}

		@Test
		void rejectsBrandChangeWhenInUse() {
			Device device = new Device("Pixel 9", "Google", DeviceState.IN_USE);

			assertThatThrownBy(() -> device.update(null, "Alphabet", null))
					.isInstanceOf(DeviceInUseException.class);
			assertThat(device.getBrand()).isEqualTo("Google");
		}

		@Test
		void rejectsRenameEvenWhenReleasingInSameRequest() {
			Device device = new Device("Pixel 9", "Google", DeviceState.IN_USE);

			assertThatThrownBy(() -> device.update("Pixel 10", null, DeviceState.AVAILABLE))
					.isInstanceOf(DeviceInUseException.class);
			assertThat(device.getState()).as("nothing applied").isEqualTo(DeviceState.IN_USE);
		}

		@Test
		void allowsStateChangeAndUnchangedValuesWhenInUse() {
			Device device = new Device("Pixel 9", "Google", DeviceState.IN_USE);

			device.update("Pixel 9", "Google", DeviceState.AVAILABLE);

			assertThat(device.getState()).isEqualTo(DeviceState.AVAILABLE);
		}

		@Test
		void rejectsBlankNewName() {
			Device device = new Device("Pixel 9", "Google", DeviceState.AVAILABLE);

			assertThatThrownBy(() -> device.update(" ", null, null)).isInstanceOf(InvalidDeviceException.class);
		}
	}

	@Nested
	class Deletion {

		@Test
		void inUseDeviceIsNotDeletable() {
			Device device = new Device("Pixel 9", "Google", DeviceState.IN_USE);

			assertThatThrownBy(device::assertDeletable).isInstanceOf(DeviceInUseException.class);
		}

		@ParameterizedTest
		@EnumSource(value = DeviceState.class, names = {"AVAILABLE", "INACTIVE"})
		void otherDevicesAreDeletable(DeviceState state) {
			Device device = new Device("Pixel 9", "Google", state);

			assertThatCode(device::assertDeletable).doesNotThrowAnyException();
		}
	}
}
