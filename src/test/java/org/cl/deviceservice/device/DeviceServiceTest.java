package org.cl.deviceservice.device;

import org.cl.deviceservice.device.domain.Device;
import org.cl.deviceservice.device.domain.DeviceRepository;
import org.cl.deviceservice.device.domain.DeviceState;
import org.cl.deviceservice.device.exception.DeviceInUseException;
import org.cl.deviceservice.device.exception.DeviceNotFoundException;
import org.cl.deviceservice.device.exception.InvalidDeviceException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DeviceServiceTest {

	@Mock
	private DeviceRepository repository;

	@InjectMocks
	private DeviceService service;

	@Test
	void createPersistsDeviceWithGivenState() {
		when(repository.save(any(Device.class))).thenAnswer(invocation -> invocation.getArgument(0));

		Device created = service.create("iPhone 17", "Apple", DeviceState.IN_USE);

		ArgumentCaptor<Device> saved = ArgumentCaptor.forClass(Device.class);
		verify(repository).save(saved.capture());
		assertThat(saved.getValue()).isSameAs(created);
		assertThat(created.getName()).isEqualTo("iPhone 17");
		assertThat(created.getBrand()).isEqualTo("Apple");
		assertThat(created.getState()).isEqualTo(DeviceState.IN_USE);
	}

	@Test
	void createDefaultsToAvailableWhenStateIsMissing() {
		when(repository.save(any(Device.class))).thenAnswer(invocation -> invocation.getArgument(0));

		Device created = service.create("iPhone 17", "Apple", null);

		assertThat(created.getState()).isEqualTo(DeviceState.AVAILABLE);
	}

	@Test
	void createRejectsInvalidDeviceWithoutSaving() {
		assertThatThrownBy(() -> service.create(" ", "Apple", null)).isInstanceOf(InvalidDeviceException.class);

		verify(repository, never()).save(any());
	}

	@Test
	void updateAppliesChangesToExistingDevice() {
		UUID id = UUID.randomUUID();
		Device existing = new Device("iPhone 17", "Apple", DeviceState.AVAILABLE);
		when(repository.findById(id)).thenReturn(Optional.of(existing));

		Device updated = service.update(id, "iPhone 17 Pro", "Apple Inc.", DeviceState.IN_USE);

		assertThat(updated).isSameAs(existing);
		assertThat(updated.getName()).isEqualTo("iPhone 17 Pro");
		assertThat(updated.getBrand()).isEqualTo("Apple Inc.");
		assertThat(updated.getState()).isEqualTo(DeviceState.IN_USE);
	}

	@Test
	void updateThrowsWhenDeviceDoesNotExist() {
		UUID id = UUID.randomUUID();
		when(repository.findById(id)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.update(id, "iPhone", "Apple", DeviceState.AVAILABLE))
				.isInstanceOf(DeviceNotFoundException.class)
				.hasMessageContaining(id.toString());
	}

	@Test
	void updatePropagatesInUseRuleViolation() {
		UUID id = UUID.randomUUID();
		Device inUse = new Device("iPhone 17", "Apple", DeviceState.IN_USE);
		when(repository.findById(id)).thenReturn(Optional.of(inUse));

		assertThatThrownBy(() -> service.update(id, "Renamed", "Apple", DeviceState.IN_USE))
				.isInstanceOf(DeviceInUseException.class);
		assertThat(inUse.getName()).isEqualTo("iPhone 17");
	}

	@Test
	void getReturnsExistingDevice() {
		UUID id = UUID.randomUUID();
		Device existing = new Device("iPhone 17", "Apple", DeviceState.AVAILABLE);
		when(repository.findById(id)).thenReturn(Optional.of(existing));

		assertThat(service.get(id)).isSameAs(existing);
	}

	@Test
	void getThrowsWhenDeviceDoesNotExist() {
		UUID id = UUID.randomUUID();
		when(repository.findById(id)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.get(id))
				.isInstanceOf(DeviceNotFoundException.class)
				.hasMessageContaining(id.toString());
	}

	@Test
	@SuppressWarnings("unchecked")
	void listQueriesRepositoryWithFiltersAndPage() {
		Pageable pageable = PageRequest.of(1, 2);
		Page<Device> page = new PageImpl<>(List.of(new Device("iPhone 17", "Apple", DeviceState.IN_USE)), pageable, 3);
		when(repository.findAll(any(Specification.class), eq(pageable))).thenReturn(page);

		assertThat(service.list("apple", DeviceState.IN_USE, pageable)).isSameAs(page);
	}

	@Test
	void deleteRemovesDeviceThatIsNotInUse() {
		UUID id = UUID.randomUUID();
		Device available = new Device("iPhone 17", "Apple", DeviceState.AVAILABLE);
		when(repository.findById(id)).thenReturn(Optional.of(available));

		service.delete(id);

		verify(repository).delete(available);
	}

	@Test
	void deleteRejectsDeviceInUse() {
		UUID id = UUID.randomUUID();
		Device inUse = new Device("iPhone 17", "Apple", DeviceState.IN_USE);
		when(repository.findById(id)).thenReturn(Optional.of(inUse));

		assertThatThrownBy(() -> service.delete(id)).isInstanceOf(DeviceInUseException.class);
		verify(repository, never()).delete(any(Device.class));
	}

	@Test
	void deleteThrowsWhenDeviceDoesNotExist() {
		UUID id = UUID.randomUUID();
		when(repository.findById(id)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.delete(id)).isInstanceOf(DeviceNotFoundException.class);
		verify(repository, never()).delete(any(Device.class));
	}
}
