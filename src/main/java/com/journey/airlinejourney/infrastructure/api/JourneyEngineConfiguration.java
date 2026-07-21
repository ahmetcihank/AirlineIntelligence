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
import com.journey.airlinejourney.infrastructure.persistence.InMemoryFlightRetailInsightRepository;
import com.journey.airlinejourney.infrastructure.persistence.InMemoryJourneyEventHistoryRepository;
import com.journey.airlinejourney.infrastructure.persistence.InMemoryJourneyInsightRepository;
import com.journey.airlinejourney.infrastructure.persistence.InMemoryJourneyRepository;
import com.journey.airlinejourney.infrastructure.persistence.InMemoryJourneySignalRepository;
import com.journey.airlinejourney.infrastructure.persistence.InMemoryPassengerJourneyStateRepository;
import com.journey.airlinejourney.infrastructure.persistence.InMemoryProcessedJourneyEventRepository;
import com.journey.airlinejourney.infrastructure.persistence.InMemorySuggestedActionRepository;

@Configuration
class JourneyEngineConfiguration {

	@Bean
	JourneyRepository journeyRepository() {
		return new InMemoryJourneyRepository();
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
	JourneyEventHistoryRepository journeyEventHistoryRepository() {
		return new InMemoryJourneyEventHistoryRepository();
	}

	@Bean
	ProcessedJourneyEventRepository processedJourneyEventRepository() {
		return new InMemoryProcessedJourneyEventRepository();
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
	JourneySignalRepository journeySignalRepository() {
		return new InMemoryJourneySignalRepository();
	}

	@Bean
	JourneyInsightDerivationService journeyInsightDerivationService() {
		return new JourneyInsightDerivationService();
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
	SuggestedActionRepository suggestedActionRepository() {
		return new InMemorySuggestedActionRepository();
	}

	@Bean
	JourneyEventConsumer journeyEventConsumer(JourneyEventProcessingService processingService) {
		return new DefaultJourneyEventConsumer(processingService);
	}
}
