package com.journey.airlinejourney.application;

import java.util.List;

import com.journey.airlinejourney.domain.action.SuggestedAction;
import com.journey.airlinejourney.domain.action.SuggestedActionDerivationService;
import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsight;
import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsightAggregationService;
import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsightRepository;
import com.journey.airlinejourney.domain.insight.JourneyInsight;
import com.journey.airlinejourney.domain.insight.JourneyInsightDerivationService;
import com.journey.airlinejourney.domain.insight.JourneyInsightRepository;
import com.journey.airlinejourney.domain.journey.Journey;
import com.journey.airlinejourney.domain.journey.JourneyRepository;
import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventHistoryRepository;
import com.journey.airlinejourney.domain.journeyevent.ProcessedJourneyEventRepository;
import com.journey.airlinejourney.domain.journeystate.PassengerJourneyState;
import com.journey.airlinejourney.domain.signal.JourneySignal;
import com.journey.airlinejourney.domain.signal.JourneySignalDerivationService;

public class JourneyEventProcessingService {

	private static final int RECENT_EVENT_LIMIT = 10;

	private final JourneyEventHistoryRepository eventHistoryRepository;
	private final ProcessedJourneyEventRepository processedEventRepository;
	private final JourneyRepository journeyRepository;
	private final PassengerJourneyStateProjectionService stateProjectionService;
	private final JourneySignalDerivationService signalDerivationService;
	private final JourneyInsightDerivationService insightDerivationService;
	private final JourneyInsightRepository journeyInsightRepository;
	private final FlightRetailInsightAggregationService flightRetailInsightAggregationService;
	private final FlightRetailInsightRepository flightRetailInsightRepository;
	private final SuggestedActionDerivationService actionDerivationService;

	public JourneyEventProcessingService(JourneyEventHistoryRepository eventHistoryRepository,
			ProcessedJourneyEventRepository processedEventRepository,
			JourneyRepository journeyRepository,
			PassengerJourneyStateProjectionService stateProjectionService,
			JourneySignalDerivationService signalDerivationService,
			JourneyInsightDerivationService insightDerivationService,
			JourneyInsightRepository journeyInsightRepository,
			FlightRetailInsightAggregationService flightRetailInsightAggregationService,
			FlightRetailInsightRepository flightRetailInsightRepository,
			SuggestedActionDerivationService actionDerivationService) {
		this.eventHistoryRepository = eventHistoryRepository;
		this.processedEventRepository = processedEventRepository;
		this.journeyRepository = journeyRepository;
		this.stateProjectionService = stateProjectionService;
		this.signalDerivationService = signalDerivationService;
		this.insightDerivationService = insightDerivationService;
		this.journeyInsightRepository = journeyInsightRepository;
		this.flightRetailInsightAggregationService = flightRetailInsightAggregationService;
		this.flightRetailInsightRepository = flightRetailInsightRepository;
		this.actionDerivationService = actionDerivationService;
	}

	public JourneyEventProcessingResult process(JourneyEvent event) {
		validateEvent(event);
		if (processedEventRepository.existsByEventId(event.getEventId())) {
			return JourneyEventProcessingResult.skippedDuplicate(null);
		}
		// Load or create the Journey aggregate root
		Journey journey = journeyRepository.findByJourneyId(event.getJourneyId())
				.orElseGet(() -> Journey.start(
						event.getJourneyId(),
						event.getPassengerId(),
						event.getOccurredAt()));

		// Apply event to aggregate root — domain logic lives here
		journey.apply(event);
		journeyRepository.save(journey);
		eventHistoryRepository.append(event);

		// Project read model from aggregate
		PassengerJourneyState state = stateProjectionService.projectFrom(journey);

		List<JourneyEvent> recentEvents = eventHistoryRepository.findRecentByJourney(event.getPassengerId(),
				event.getJourneyId(), RECENT_EVENT_LIMIT);
		List<JourneySignal> signals = signalDerivationService.derive(state, event, recentEvents);
		List<JourneyInsight> insights = insightDerivationService.derive(state, signals, recentEvents);
		insights.forEach(journeyInsightRepository::save);
		List<FlightRetailInsight> flightRetailInsights = aggregateFlightRetailInsights(state);
		flightRetailInsights.forEach(flightRetailInsightRepository::save);
		List<SuggestedAction> suggestedActions = actionDerivationService.derive(insights);
		processedEventRepository.markProcessed(event.getEventId());
		return JourneyEventProcessingResult.processed(state, signals, insights, flightRetailInsights,
				suggestedActions);
	}

	private List<FlightRetailInsight> aggregateFlightRetailInsights(PassengerJourneyState state) {
		return state.getFlightContext()
				.map(flightContext -> journeyInsightRepository.findByFlightKey(flightContext.flightKey()))
				.map(recentInsights -> flightRetailInsightAggregationService.aggregate(state, recentInsights))
				.orElse(List.of());
	}

	private void validateEvent(JourneyEvent event) {
		if (event == null) {
			throw new IllegalArgumentException("event cannot be null");
		}
		if (event.getEventId() == null || event.getEventId().isBlank()) {
			throw new IllegalArgumentException("eventId cannot be null or blank");
		}
		if (event.getEventVersion() < 1) {
			throw new IllegalArgumentException("eventVersion must be at least 1");
		}
		if (event.getPassengerId() == null || event.getPassengerId().isBlank()) {
			throw new IllegalArgumentException("passengerId cannot be null or blank");
		}
		if (event.getJourneyId() == null || event.getJourneyId().isBlank()) {
			throw new IllegalArgumentException("journeyId cannot be null or blank");
		}
		if (event.getType() == null) {
			throw new IllegalArgumentException("event type cannot be null");
		}
		if (event.getOccurredAt() == null) {
			throw new IllegalArgumentException("occurredAt cannot be null");
		}
	}
}
