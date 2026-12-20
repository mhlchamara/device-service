package org.cl.deviceservice.device.domain;

import jakarta.persistence.EntityManager;
import org.cl.deviceservice.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.liquibase.autoconfigure.LiquibaseAutoConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Runs against a real PostgreSQL (Testcontainers) with the Liquibase schema, so the JPA mapping,
 * constraints and derived queries are verified against the production database engine.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ImportAutoConfiguration(LiquibaseAutoConfiguration.class)
@Import(TestcontainersConfiguration.class)
class DeviceRepositoryTest {

	private static final Pageable FIRST_PAGE = PageRequest.of(0, 20);

	@Autowired
	private DeviceRepository repository;

	@Autowired
	private EntityManager entityManager;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@BeforeEach
	void setUp() {
		repository.deleteAll();
	}

	@Test
	void persistAssignsIdCreationTimeAndVersion() {
		Instant before = Instant.now().truncatedTo(ChronoUnit.MILLIS);

		Device saved = repository.saveAndFlush(new Device("iPhone 17", "Apple", DeviceState.AVAILABLE));
		entityManager.clear();

		Device loaded = repository.findById(saved.getId()).orElseThrow();
		assertThat(loaded.getId()).isNotNull();
		assertThat(loaded.getName()).isEqualTo("iPhone 17");
		assertThat(loaded.getBrand()).isEqualTo("Apple");
		assertThat(loaded.getState()).isEqualTo(DeviceState.AVAILABLE);
		assertThat(loaded.getCreationTime()).isAfterOrEqualTo(before);
		assertThat(loaded.getVersion()).isZero();
	}

	@Test
	void updateKeepsCreationTimeAndIncrementsVersion() {
		Device saved = repository.saveAndFlush(new Device("iPhone 17", "Apple", DeviceState.AVAILABLE));
		Instant created = saved.getCreationTime();
		entityManager.clear();

		Device loaded = repository.findById(saved.getId()).orElseThrow();
		loaded.update("iPhone 17 Pro", null, DeviceState.IN_USE);
		repository.saveAndFlush(loaded);
		entityManager.clear();

		Device reloaded = repository.findById(saved.getId()).orElseThrow();
		assertThat(reloaded.getName()).isEqualTo("iPhone 17 Pro");
		assertThat(reloaded.getState()).isEqualTo(DeviceState.IN_USE);
		assertThat(reloaded.getCreationTime()).isEqualTo(created);
		assertThat(reloaded.getVersion()).isEqualTo(1);
	}

	@Test
	void stateIsStoredAsText() {
		Device saved = repository.saveAndFlush(new Device("Galaxy S26", "Samsung", DeviceState.IN_USE));

		String state = jdbcTemplate.queryForObject(
				"SELECT state FROM devices WHERE id = ?", String.class, saved.getId());
		assertThat(state).isEqualTo("IN_USE");
	}

	@Test
	void databaseRejectsUnknownState() {
		assertThatThrownBy(() -> jdbcTemplate.update(
				"INSERT INTO devices (id, name, brand, state) VALUES (?, 'x', 'y', 'BROKEN')", UUID.randomUUID()))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void specificationWithoutFiltersMatchesAllDevices() {
		saveSampleDevices();

		assertThat(repository.findAll(DeviceSpecifications.matching(null, null), FIRST_PAGE))
				.extracting(Device::getName)
				.containsExactlyInAnyOrder("iPhone 17", "iPad Air", "Pixel 9", "Galaxy S26");
	}

	@Test
	void specificationFiltersByBrandIgnoringCase() {
		saveSampleDevices();

		assertThat(repository.findAll(DeviceSpecifications.matching("APPLE", null), FIRST_PAGE))
				.extracting(Device::getName)
				.containsExactlyInAnyOrder("iPhone 17", "iPad Air");
	}

	@Test
	void specificationFiltersByState() {
		saveSampleDevices();

		assertThat(repository.findAll(DeviceSpecifications.matching(null, DeviceState.IN_USE), FIRST_PAGE))
				.extracting(Device::getName)
				.containsExactlyInAnyOrder("iPhone 17", "Pixel 9");
	}

	@Test
	void specificationCombinesBrandAndState() {
		saveSampleDevices();

		assertThat(repository.findAll(DeviceSpecifications.matching("apple", DeviceState.IN_USE), FIRST_PAGE))
				.extracting(Device::getName)
				.containsExactly("iPhone 17");
	}

	@Test
	void specificationTreatsWildcardsLiterally() {
		saveSampleDevices();

		assertThat(repository.findAll(DeviceSpecifications.matching("%", null), FIRST_PAGE)).isEmpty();
	}

	private void saveSampleDevices() {
		repository.saveAllAndFlush(List.of(
				new Device("iPhone 17", "Apple", DeviceState.IN_USE),
				new Device("iPad Air", "apple", DeviceState.INACTIVE),
				new Device("Pixel 9", "Google", DeviceState.IN_USE),
				new Device("Galaxy S26", "Samsung", DeviceState.AVAILABLE)));
	}
}
