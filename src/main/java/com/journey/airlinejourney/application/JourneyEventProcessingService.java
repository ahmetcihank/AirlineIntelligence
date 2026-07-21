package com.journey.airlinejourney.application;

import java.util.List;

import com.journey.airlinejourney.domain.action.SuggestedAction;
import com.journey.airlinejourney.domain.action.SuggestedActionDerivationService;
import com.journey.airlinejourney.domain.insight.JourneyInsight;
import com.journey.airlinejourney.domain.insight.JourneyInsightDerivationService;
import com.journey.airlinejourney.domain.insight.JourneyInsightRepository;
import com.journey.airlinejourney.domain.journey.Journey;
import com.journey.airlinejourney.domain.journey.JourneyInsightsGeneratedEvent;
import com.journey.airlinejourney.domain.journey.JourneyRepository;
import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventHistoryRepository;
import com.journey.airlinejourney.domain.journeyevent.ProcessedJourneyEventRepository;
import com.journey.airlinejourney.domain.signal.JourneySignal;
import com.journey.airlinejourney.domain.signal.JourneySignalDerivationService;
import com.journey.airlinejourney.domain.signal.JourneySignalRepository;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.annotation.Transactional;

public class JourneyEventProcessingService {

	private static final int RECENT_EVENT_LIMIT = 10;

	private final JourneyEventHistoryRepository eventHistoryRepository;
	private final ProcessedJourneyEventRepository processedEventRepository;
	private final JourneyRepository journeyRepository;
	private final PassengerJourneyStateProjectionService stateProjectionService;
	private final JourneySignalDerivationService signalDerivationService;
	private final JourneySignalRepository signalRepository;
	private final JourneyInsightDerivationService insightDerivationService;
	private final JourneyInsightRepository journeyInsightRepository;
	private final SuggestedActionDerivationService actionDerivationService;
	private final ApplicationEventPublisher eventPublisher;

	public JourneyEventProcessingService(JourneyEventHistoryRepository eventHistoryRepository,
			ProcessedJourneyEventRepository processedEventRepository,
			JourneyRepository journeyRepository,
			PassengerJourneyStateProjectionService stateProjectionService,
			JourneySignalDerivationService signalDerivationService,
			JourneySignalRepository signalRepository,
			JourneyInsightDerivationService insightDerivationService,
			JourneyInsightRepository journeyInsightRepository,
			SuggestedActionDerivationService actionDerivationService,
			ApplicationEventPublisher eventPublisher) {
		this.eventHistoryRepository = eventHistoryRepository;
		this.processedEventRepository = processedEventRepository;
		this.journeyRepository = journeyRepository;
		this.stateProjectionService = stateProjectionService;
		this.signalDerivationService = signalDerivationService;
		this.signalRepository = signalRepository;
		this.insightDerivationService = insightDerivationService;
		this.journeyInsightRepository = journeyInsightRepository;
		this.actionDerivationService = actionDerivationService;
		this.eventPublisher = eventPublisher;
	}

	//@Transactional
	public JourneyEventProcessingResult process(JourneyEvent event) {
		validateEvent(event);
		if (processedEventRepository.existsByEventId(event.getEventId())) {
			return JourneyEventProcessingResult.skippedDuplicate(null);
		}

		Journey journey = journeyRepository.findByJourneyId(event.getJourneyId())
				.orElseGet(() -> Journey.start(
						event.getJourneyId(),
						event.getPassengerId(),
						event.getOccurredAt()));

		journey.apply(event);
		journeyRepository.save(journey);
		eventHistoryRepository.append(event);

		List<JourneyEvent> recentEvents = eventHistoryRepository.findRecentByJourney(event.getPassengerId(),
				event.getJourneyId(), RECENT_EVENT_LIMIT);

		List<JourneySignal> signals = signalDerivationService.derive(journey, event, recentEvents);
		signals.forEach(signalRepository::save);

		List<JourneyInsight> insights = insightDerivationService.derive(journey, signals, recentEvents);
		insights.forEach(journeyInsightRepository::save);

		if (!insights.isEmpty() && journey.getFlightContext().isPresent()) {
			eventPublisher.publishEvent(new JourneyInsightsGeneratedEvent(
					journey.getJourneyId(), journey.getFlightContext().get(), insights));
		}

		List<SuggestedAction> suggestedActions = actionDerivationService.derive(insights);
		processedEventRepository.markProcessed(event.getEventId());

		PassengerJourneyState state = stateProjectionService.projectFrom(journey);
		return JourneyEventProcessingResult.processed(state, signals, insights, suggestedActions);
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
