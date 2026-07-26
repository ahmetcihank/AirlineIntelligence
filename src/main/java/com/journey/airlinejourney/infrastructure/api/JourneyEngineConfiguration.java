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
import com.journey.airlinejourney.domain.insight.JourneyInsightDerivationService;
import com.journey.airlinejourney.domain.insight.JourneyInsightRepository;
import com.journey.airlinejourney.domain.journey.JourneyRepository;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventHistoryRepository;
import com.journey.airlinejourney.domain.journeyevent.ProcessedJourneyEventRepository;
import com.journey.airlinejourney.domain.signal.JourneySignalDerivationService;
import com.journey.airlinejourney.domain.signal.JourneySignalRepository;
import com.journey.airlinejourney.infrastructure.messaging.DefaultJourneyEventConsumer;
import com.journey.airlinejourney.infrastructure.persistence.InMemoryPassengerJourneyStateRepository;

/**
 * Profile-agnostic wiring for the journey engine: derivation services, the processing service and
 * supporting collaborators that behave identically regardless of the active persistence profile.
 * Repository bean selection lives in the profile-specific configurations
 * ({@code InMemoryPersistenceConfiguration} / {@code JpaPersistenceConfiguration}).
 */
@Configuration
class JourneyEngineConfiguration {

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
	PassengerJourneyStateProjectionService passengerJourneyStateProjectionService(
			PassengerJourneyStateRepository stateRepository) {
		return new PassengerJourneyStateProjectionService(stateRepository);
	}

	// The passenger journey state is an in-memory projection in both profiles; it has no JPA adapter.
	@Bean
	PassengerJourneyStateRepository passengerJourneyStateRepository() {
		return new InMemoryPassengerJourneyStateRepository();
	}

	@Bean
	JourneySignalDerivationService journeySignalDerivationService() {
		return new JourneySignalDerivationService();
	}

	@Bean
	JourneyInsightDerivationService journeyInsightDerivationService() {
		return new JourneyInsightDerivationService();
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
	JourneyEventConsumer journeyEventConsumer(JourneyEventProcessingService processingService) {
		return new DefaultJourneyEventConsumer(processingService);
	}
}
