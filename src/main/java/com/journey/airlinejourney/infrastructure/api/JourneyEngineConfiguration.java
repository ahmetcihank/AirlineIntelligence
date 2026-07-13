package com.journey.airlinejourney.infrastructure.api;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.journey.airlinejourney.infrastructure.persistence.InMemorySuggestedActionRepository;
import com.journey.airlinejourney.domain.action.SuggestedActionDerivationService;
import com.journey.airlinejourney.domain.action.SuggestedActionRepository;
import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsightAggregationService;
import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsightRepository;
import com.journey.airlinejourney.infrastructure.persistence.InMemoryFlightRetailInsightRepository;
import com.journey.airlinejourney.infrastructure.persistence.InMemoryJourneyRepository;
import com.journey.airlinejourney.domain.journey.JourneyRepository;
import com.journey.airlinejourney.infrastructure.persistence.InMemoryJourneyEventHistoryRepository;
import com.journey.airlinejourney.infrastructure.persistence.InMemoryProcessedJourneyEventRepository;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventHistoryRepository;
import com.journey.airlinejourney.application.JourneyEventProcessingService;
import com.journey.airlinejourney.domain.journeyevent.ProcessedJourneyEventRepository;
import com.journey.airlinejourney.domain.insight.JourneyInsightDerivationService;
import com.journey.airlinejourney.domain.insight.JourneyInsightRepository;
import com.journey.airlinejourney.infrastructure.persistence.InMemoryJourneyInsightRepository;
import com.journey.airlinejourney.infrastructure.persistence.InMemoryPassengerJourneyStateRepository;
import com.journey.airlinejourney.application.PassengerJourneyStateProjectionService;
import com.journey.airlinejourney.domain.journeystate.PassengerJourneyStateRepository;
import com.journey.airlinejourney.infrastructure.messaging.DefaultJourneyEventConsumer;
import com.journey.airlinejourney.application.JourneyEventConsumer;
import com.journey.airlinejourney.infrastructure.persistence.InMemoryJourneySignalRepository;
import com.journey.airlinejourney.domain.signal.JourneySignalDerivationService;
import com.journey.airlinejourney.domain.signal.JourneySignalRepository;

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
			JourneyInsightDerivationService insightDerivationService,
			JourneyInsightRepository journeyInsightRepository,
			FlightRetailInsightAggregationService flightRetailInsightAggregationService,
			FlightRetailInsightRepository flightRetailInsightRepository,
			SuggestedActionDerivationService actionDerivationService) {
		return new JourneyEventProcessingService(eventHistoryRepository, processedEventRepository,
				journeyRepository, stateProjectionService, signalDerivationService, insightDerivationService,
				journeyInsightRepository, flightRetailInsightAggregationService, flightRetailInsightRepository,
				actionDerivationService);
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
	JourneySignalDerivationService journeySignalDerivationService(JourneySignalRepository signalRepository) {
		return new JourneySignalDerivationService(signalRepository);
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
	FlightRetailInsightAggregationService flightRetailInsightAggregationService() {
		return new FlightRetailInsightAggregationService();
	}

	@Bean
	FlightRetailInsightRepository flightRetailInsightRepository() {
		return new InMemoryFlightRetailInsightRepository();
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
