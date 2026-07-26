package com.journey.airlinejourney.infrastructure.persistence;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.transaction.PlatformTransactionManager;

import com.journey.airlinejourney.domain.action.SuggestedActionRepository;
import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsightRepository;
import com.journey.airlinejourney.domain.insight.JourneyInsightRepository;
import com.journey.airlinejourney.domain.journey.JourneyRepository;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventHistoryRepository;
import com.journey.airlinejourney.domain.journeyevent.ProcessedJourneyEventRepository;
import com.journey.airlinejourney.domain.signal.JourneySignalRepository;

/**
 *
 * In-memory persistence wiring for local development and lightweight test runs. Active under the
 * {@code inmemory} profile (the default). No datasource, JPA or Flyway is required — those
 * auto-configurations are excluded in {@code application-inmemory.properties}.
 */
@Configuration
@Profile("inmemory")
class InMemoryPersistenceConfiguration {

	@Bean
	JourneyRepository journeyRepository() {
		return new InMemoryJourneyRepository();
	}

	@Bean
	JourneyEventHistoryRepository journeyEventHistoryRepository() {
		return new InMemoryJourneyEventHistoryRepository();
	}

	@Bean
	ProcessedJourneyEventRepository processedJourneyEventRepository() {
		return new InMemoryProcessedJourneyEventRepository();
	}

	@Bean
	JourneySignalRepository journeySignalRepository() {
		return new InMemoryJourneySignalRepository();
	}

	@Bean
	JourneyInsightRepository journeyInsightRepository() {
		return new InMemoryJourneyInsightRepository();
	}

	@Bean
	FlightRetailInsightRepository flightRetailInsightRepository() {
		return new InMemoryFlightRetailInsightRepository();
	}

	@Bean
	SuggestedActionRepository suggestedActionRepository() {
		return new InMemorySuggestedActionRepository();
	}

	/**
	 * With no datasource there is no JPA transaction manager, so provide a resourceless one. It lets
	 * {@code @Transactional} methods run and {@code @TransactionalEventListener(AFTER_COMMIT)}
	 * listeners fire without any real database transaction.
	 */
	@Bean
	PlatformTransactionManager transactionManager() {
		return new ResourcelessTransactionManager();
	}
}
