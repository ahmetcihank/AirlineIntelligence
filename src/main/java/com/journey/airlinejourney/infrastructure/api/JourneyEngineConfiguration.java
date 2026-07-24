package com.journey.airlinejourney.infrastructure.api;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.journey.airlinejourney.application.JourneyEventConsumer;
import com.journey.airlinejourney.application.JourneyEventProcessingService;
import com.journey.airlinejourney.application.PassengerJourneyStateProjectionService;
import com.journey.airlinejourney.application.PassengerJourneyStateRepository;
import com.journey.airlinejourney.domain.action.SuggestedActionDerivationService;
import com.journey.airlinejourney.domain.action.SuggestedActionRepository;
import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsightDerivationService;
import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsightRepository;
import com.journey.airlinejourney.domain.insight.JourneyInsightDerivationService;
import com.journey.airlinejourney.domain.insight.JourneyInsightRepository;
import com.journey.airlinejourney.domain.journey.JourneyRepository;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventHistoryRepository;
import com.journey.airlinejourney.domain.journeyevent.ProcessedJourneyEventRepository;
import com.journey.airlinejourney.domain.signal.JourneySignalDerivationService;
import com.journey.airlinejourney.domain.signal.JourneySignalRepository;
import com.journey.airlinejourney.infrastructure.messaging.DefaultJourneyEventConsumer;
import com.journey.airlinejourney.infrastructure.persistence.InMemoryPassengerJourneyStateRepository;
import com.journey.airlinejourney.infrastructure.persistence.jpa.FlightRetailInsightJpaRepository;
import com.journey.airlinejourney.infrastructure.persistence.jpa.JourneyEventJpaRepository;
import com.journey.airlinejourney.infrastructure.persistence.jpa.JourneyEventJsonMapper;
import com.journey.airlinejourney.infrastructure.persistence.jpa.JourneyInsightJpaRepository;
import com.journey.airlinejourney.infrastructure.persistence.jpa.JourneyJpaRepository;
import com.journey.airlinejourney.infrastructure.persistence.jpa.JourneySignalJpaRepository;
import com.journey.airlinejourney.infrastructure.persistence.jpa.JpaFlightRetailInsightRepository;
import com.journey.airlinejourney.infrastructure.persistence.jpa.JpaJourneyEventHistoryRepository;
import com.journey.airlinejourney.infrastructure.persistence.jpa.JpaJourneyInsightRepository;
import com.journey.airlinejourney.infrastructure.persistence.jpa.JpaJourneyRepository;
import com.journey.airlinejourney.infrastructure.persistence.jpa.JpaJourneySignalRepository;
import com.journey.airlinejourney.infrastructure.persistence.jpa.JpaProcessedJourneyEventRepository;
import com.journey.airlinejourney.infrastructure.persistence.jpa.JpaSuggestedActionRepository;
import com.journey.airlinejourney.infrastructure.persistence.jpa.ProcessedJourneyEventJpaRepository;
import com.journey.airlinejourney.infrastructure.persistence.jpa.SuggestedActionJpaRepository;

@Configuration
class JourneyEngineConfiguration {

	@Bean
	JourneyRepository journeyRepository(JourneyJpaRepository jpaRepository) {
		return new JpaJourneyRepository(jpaRepository);
	}

	@Bean
	JourneyEventProcessingService journeyEventProcessingService(JourneyEventHistoryRepository eventHistoryRepository,
			ProcessedJourneyEventRepository processedEventRepository,
			JourneyRepository journeyRepository,
			PassengerJourneyStateProjectionService stateProjectionService,
			JourneySignalDerivationService signalDerivationService,
			JourneySignalRepository signalRepository,
			JourneyInsightDerivationService insightDerivationService,
			JourneyInsightRepository journeyInsightRepository,
			SuggestedActionDerivationService actionDerivationService,
			org.springframework.context.ApplicationEventPublisher eventPublisher) {
		return new JourneyEventProcessingService(eventHistoryRepository, processedEventRepository,
				journeyRepository, stateProjectionService, signalDerivationService, signalRepository,
				insightDerivationService, journeyInsightRepository, actionDerivationService, eventPublisher);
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
	PassengerJourneyStateProjectionService passengerJourneyStateProjectionService(
			PassengerJourneyStateRepository stateRepository) {
		return new PassengerJourneyStateProjectionService(stateRepository);
	}

	@Bean
	PassengerJourneyStateRepository passengerJourneyStateRepository() {
		return new InMemoryPassengerJourneyStateRepository();
	}

	@Bean
	JourneySignalDerivationService journeySignalDerivationService() {
		return new JourneySignalDerivationService();
	}

	@Bean
	JourneySignalRepository journeySignalRepository(JourneySignalJpaRepository jpaRepository) {
		return new JpaJourneySignalRepository(jpaRepository);
	}

	@Bean
	JourneyInsightDerivationService journeyInsightDerivationService() {
		return new JourneyInsightDerivationService();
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
	FlightRetailInsightDerivationService flightRetailInsightDerivationService(Clock clock) {
		return new FlightRetailInsightDerivationService(clock);
	}

	@Bean
	Clock clock() {
		return Clock.systemUTC();
	}

	@Bean
	SuggestedActionDerivationService suggestedActionDerivationService(SuggestedActionRepository actionRepository) {
		return new SuggestedActionDerivationService(actionRepository);
	}

	@Bean
	SuggestedActionRepository suggestedActionRepository(SuggestedActionJpaRepository jpaRepository) {
		return new JpaSuggestedActionRepository(jpaRepository);
	}

	@Bean
	JourneyEventConsumer journeyEventConsumer(JourneyEventProcessingService processingService) {
		return new DefaultJourneyEventConsumer(processingService);
	}
}
