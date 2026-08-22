package com.journey.airlinejourney.infrastructure.demo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Profile-agnostic demo cleaner, active only under the {@code demo} profile.
 *
 * <p><strong>MVP assumption:</strong> the demo profile owns a dedicated demo database, so the
 * cleaner wipes the relevant tables completely rather than trying to distinguish demo rows from
 * real ones. When a {@link JdbcTemplate} is present (the demo profile is layered on the
 * PostgreSQL persistence), the tables are truncated. When no datasource exists (the default demo
 * setup runs on the in-memory store), each restart begins with empty repositories, so there is
 * nothing to clear and the cleaner is a no-op.
 */
@Component
@Profile("demo")
public class DefaultDemoDataCleaner implements DemoDataCleaner {

	private static final Logger log = LoggerFactory.getLogger(DefaultDemoDataCleaner.class);

	// The full set of pipeline-owned tables, wiped as a unit so no derived artefacts survive a reseed.
	private static final String TRUNCATE_ALL = "TRUNCATE TABLE journey, journey_event_history, journey_signal, "
			+ "journey_insight, suggested_action, flight_retail_insight, processed_journey_event";

	private final ObjectProvider<JdbcTemplate> jdbcTemplateProvider;

	public DefaultDemoDataCleaner(ObjectProvider<JdbcTemplate> jdbcTemplateProvider) {
		this.jdbcTemplateProvider = jdbcTemplateProvider;
	}

	@Override
	public void clear() {
		JdbcTemplate jdbcTemplate = jdbcTemplateProvider.getIfAvailable();
		if (jdbcTemplate == null) {
			log.info("No datasource present (in-memory demo store); nothing to clear before seeding");
			return;
		}
		log.info("Clearing previously seeded demo data from the demo database");
		jdbcTemplate.execute(TRUNCATE_ALL);
	}
}
