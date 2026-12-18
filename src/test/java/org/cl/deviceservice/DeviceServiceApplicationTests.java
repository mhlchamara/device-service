package org.cl.deviceservice;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class DeviceServiceApplicationTests {

	@Test
	void contextLoads() {
		// Starts the full context against PostgreSQL: Liquibase runs and Hibernate validates the schema.
	}
}
