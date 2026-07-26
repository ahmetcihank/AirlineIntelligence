package com.journey.airlinejourney.infrastructure.persistence.jpa;

import java.time.Clock;

import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

import com.journey.airlinejourney.domain.action.SuggestedActionRepository;
import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsightRepository;
import com.journey.airlinejourney.domain.insight.JourneyInsightRepository;
import com.journey.airlinejourney.domain.journey.JourneyRepository;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventHistoryRepository;
import com.journey.airlinejourney.domain.journeyevent.ProcessedJourneyEventRepository;
import com.journey.airlinejourney.domain.signal.JourneySignalRepository;

/**
 * PostgreSQL/JPA persistence wiring. Active under the {@code postgres} profile. Enabling the JPA
 * infrastructure ({@link EnableJpaRepositories} / {@link EntityScan}) here — rather than on the
 * application class — keeps it out of the default {@code inmemory} profile so no datasource is
 * required there. Datasource and Flyway configuration live in {@code application-postgres.properties}.
 */
@Configuration
@Profile("postgres")
@EntityScan("com.journey.airlinejourney.infrastructure.persistence")
@EnableJpaRepositories("com.journey.airlinejourney.infrastructure.persistence")
class JpaPersistenceConfiguration {

	@Bean
	JourneyRepository journeyRepository(JourneyJpaRepository jpaRepository) {
		return new JpaJourneyRepository(jpaRepository);
	}

	@Bean
	JourneyEventHistoryRepository journeyEventHistoryRepository(JourneyEventJpaRepository jpaRepository,
			JourneyEventJsonMapper jsonMapper) {
		return new JpaJourneyEventHistoryRepository(jpaRepository, jsonMapper);
	}

	@Bean
	ProcessedJourneyEventRepository processedJourneyEventRepository(ProcessedJourneyEventJpaRepository jpaRepository,
			Clock clock) {
		return new JpaProcessedJourneyEventRepository(jpaRepository, clock);
	}

	@Bean
	JourneySignalRepository journeySignalRepository(JourneySignalJpaRepository jpaRepository) {
		return new JpaJourneySignalRepository(jpaRepository);
	}

	@Bean
	JourneyInsightRepository journeyInsightRepository(JourneyInsightJpaRepository jpaRepository) {
		return new JpaJourneyInsightRepository(jpaRepository);
	}

	@Bean
	FlightRetailInsightRepository flightRetailInsightRepository(FlightRetailInsightJpaRepository jpaRepository) {
		return new JpaFlightRetailInsightRepository(jpaRepository);
	}

	@Bean
	SuggestedActionRepository suggestedActionRepository(SuggestedActionJpaRepository jpaRepository) {
		return new JpaSuggestedActionRepository(jpaRepository);
	}
}
