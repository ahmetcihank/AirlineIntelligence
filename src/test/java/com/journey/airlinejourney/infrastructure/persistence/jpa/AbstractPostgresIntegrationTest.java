package com.journey.airlinejourney.infrastructure.persistence.jpa;

import com.journey.demo.JourneyInsightsApplication;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Base for persistence integration tests. Uses a single PostgreSQL container shared across all
 * integration test classes (started once, reaped on JVM shutdown) so the Spring context cache is
 * reused. Flyway builds the schema; {@code spring.jpa.hibernate.ddl-auto=validate} then verifies
 * the JPA mappings against it.
 *
 * <p>The configuration class is named explicitly rather than discovered: {@code @SpringBootTest}
 * searches <em>upwards</em> from the test's own package, and {@link JourneyInsightsApplication} lives in
 * {@code com.journey.demo}, which is not an ancestor of this one.
 *
 * <p>The profile is activated <strong>here</strong>, not left to each subclass. The default
 * profile is {@code inmemory}, which excludes the datasource auto-configuration outright, so a
 * subclass that forgot to ask for {@code postgres} would start a PostgreSQL container, run Flyway
 * against nothing, and quietly exercise the in-memory maps instead — passing while proving
 * nothing about the JPA adapters it is named after.
 *
 * <p>Every integration test in the build shares this one container, the ancillary view tests
 * included. Giving each class its own looked tidier and was not: seven PostgreSQL instances in a
 * Rancher or Colima VM is enough for one to be killed under memory pressure, and since Spring
 * reuses a single cached context across them, the casualty is whichever container that context
 * happened to be pointed at.
 *
 * <p>Requires a running Docker daemon. On Rancher Desktop the socket is not where Testcontainers
 * looks by default; see the README note on DOCKER_HOST.
 */
@SpringBootTest(classes = JourneyInsightsApplication.class)
@ActiveProfiles("postgres")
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
