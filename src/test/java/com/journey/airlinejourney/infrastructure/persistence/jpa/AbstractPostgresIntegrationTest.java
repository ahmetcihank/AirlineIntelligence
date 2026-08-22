package com.journey.airlinejourney.infrastructure.persistence.jpa;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Base for persistence integration tests. Uses a single PostgreSQL container shared across all
 * integration test classes (started once, reaped on JVM shutdown) so the Spring context cache is
 * reused. Flyway builds the schema; {@code spring.jpa.hibernate.ddl-auto=validate} then verifies
 * the JPA mappings against it.
 *
 * <p>Requires a running Docker daemon.
 */
@SpringBootTest
public abstract class AbstractPostgresIntegrationTest {

	static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

	static {
		POSTGRES.start();
	}

	@DynamicPropertySource
	static void datasourceProperties(DynamicPropertyRegistry registry) {
		registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
		registry.add("spring.datasource.username", POSTGRES::getUsername);
		registry.add("spring.datasource.password", POSTGRES::getPassword);
	}
}
