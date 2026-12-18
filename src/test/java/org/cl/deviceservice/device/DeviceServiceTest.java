package org.cl.deviceservice.device;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.mockito.ArgumentMatchers.any;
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
		assertThatIllegalArgumentException().isThrownBy(() -> service.create(" ", "Apple", null));

		verify(repository, never()).save(any());
	}
}
