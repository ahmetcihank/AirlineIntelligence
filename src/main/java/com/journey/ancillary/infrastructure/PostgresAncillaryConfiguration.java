package com.journey.ancillary.infrastructure;

import java.time.Clock;

import com.journey.ancillary.domain.AncillaryBucketRefresher;
import com.journey.ancillary.domain.AncillaryBucketRepository;
import com.journey.ancillary.domain.JourneyProductOutcomeRepository;
import com.journey.ancillary.domain.RouteAncillaryInsightRepository;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Ancillary wiring for the {@code postgres} profile: the materialized view is the read model and an
 * hourly job keeps it current. Scheduling is enabled here rather than on the application class so
 * the in-memory profile — which has nothing to schedule — does not start a scheduler at all.
 */
@Configuration
@Profile("postgres")
@EnableScheduling
class PostgresAncillaryConfiguration {

	/** One bean behind all three reference-data ports; see the in-memory configuration for why. */
	@Bean
	JdbcAncillaryReferenceData ancillaryReferenceData(JdbcTemplate jdbcTemplate) {
		return new JdbcAncillaryReferenceData(jdbcTemplate);
	}

	@Bean
	JourneyProductOutcomeRepository journeyProductOutcomeRepository(JdbcTemplate jdbcTemplate) {
		return new JdbcJourneyProductOutcomeRepository(jdbcTemplate);
	}

	@Bean
	RouteAncillaryInsightRepository routeAncillaryInsightRepository(JdbcTemplate jdbcTemplate) {
		return new JdbcRouteAncillaryInsightRepository(jdbcTemplate);
	}

	@Bean
	AncillaryBucketRepository ancillaryBucketRepository(JdbcTemplate jdbcTemplate) {
		return new JdbcAncillaryBucketRepository(jdbcTemplate);
	}

	@Bean
	AncillaryBucketRefresher ancillaryBucketRefresher(JdbcTemplate jdbcTemplate,
			ApplicationEventPublisher eventPublisher, Clock clock) {
		return new PostgresAncillaryBucketRefresher(jdbcTemplate, eventPublisher, clock);
	}

	@Bean
	AncillaryBucketRefreshJob ancillaryBucketRefreshJob(
			com.journey.ancillary.application.AncillaryRefreshService refreshService) {
		return new AncillaryBucketRefreshJob(refreshService);
	}
}
