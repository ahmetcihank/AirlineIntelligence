package com.journey.airlinejourney.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.journey.airlinejourney.infrastructure.persistence.InMemorySuggestedActionRepository;
import com.journey.airlinejourney.domain.action.SuggestedAction;
import com.journey.airlinejourney.domain.action.SuggestedActionDerivationService;
import com.journey.airlinejourney.domain.action.SuggestedActionType;
import com.journey.airlinejourney.domain.insight.BusinessImpactType;
import com.journey.airlinejourney.domain.insight.InsightSeverity;
import com.journey.airlinejourney.domain.insight.JourneyInsight;
import com.journey.airlinejourney.domain.insight.JourneyInsightDerivationService;
import com.journey.airlinejourney.domain.insight.JourneyInsightType;
import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsight;
import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsightAggregationService;
import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsightSeverity;
import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsightType;
import com.journey.airlinejourney.domain.flightinsight.FlightRetailImpactType;
import com.journey.airlinejourney.infrastructure.persistence.InMemoryJourneyRepository;
import com.journey.airlinejourney.domain.journey.JourneyStage;
import com.journey.airlinejourney.domain.journeyevent.FlightContext;
import com.journey.airlinejourney.infrastructure.persistence.InMemoryJourneyEventHistoryRepository;
import com.journey.airlinejourney.infrastructure.persistence.InMemoryFlightRetailInsightRepository;
import com.journey.airlinejourney.infrastructure.persistence.InMemoryJourneyInsightRepository;
import com.journey.airlinejourney.infrastructure.persistence.InMemoryProcessedJourneyEventRepository;
import com.journey.airlinejourney.infrastructure.persistence.InMemoryPassengerJourneyStateRepository;
import com.journey.airlinejourney.infrastructure.persistence.InMemoryJourneySignalRepository;
import com.journey.airlinejourney.domain.journeyevent.CheckoutAbandoned;
import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventType;
import com.journey.airlinejourney.domain.journeyevent.PaymentFailed;
import com.journey.airlinejourney.domain.journeyevent.ProductRemovedFromBasket;
import com.journey.airlinejourney.domain.journeystate.PaymentStatus;
import com.journey.airlinejourney.domain.signal.JourneySignal;
import com.journey.airlinejourney.domain.signal.JourneySignalDerivationService;
import com.journey.airlinejourney.domain.signal.JourneySignalType;

class JourneyEventProcessingServiceTest {

	private InMemoryJourneyEventHistoryRepository historyRepository;
	private InMemoryProcessedJourneyEventRepository processedEventRepository;
	private InMemoryJourneySignalRepository signalRepository;
	private InMemoryJourneyInsightRepository journeyInsightRepository;
	private InMemoryFlightRetailInsightRepository flightRetailInsightRepository;
	private InMemorySuggestedActionRepository actionRepository;
	private JourneyEventProcessingService processingService;

	@BeforeEach
	void setUp() {
		historyRepository = new InMemoryJourneyEventHistoryRepository();
		processedEventRepository = new InMemoryProcessedJourneyEventRepository();
		signalRepository = new InMemoryJourneySignalRepository();
		journeyInsightRepository = new InMemoryJourneyInsightRepository();
		flightRetailInsightRepository = new InMemoryFlightRetailInsightRepository();
		actionRepository = new InMemorySuggestedActionRepository();
		processingService = new JourneyEventProcessingService(
				historyRepository,
				processedEventRepository,
				new InMemoryJourneyRepository(),
				new PassengerJourneyStateProjectionService(new InMemoryPassengerJourneyStateRepository()),
				new JourneySignalDerivationService(signalRepository),
				new JourneyInsightDerivationService(),
				journeyInsightRepository,
				new FlightRetailInsightAggregationService(),
				flightRetailInsightRepository,
				new SuggestedActionDerivationService(actionRepository));
	}

	@Test
	void shouldProcessEventEndToEnd() {
		JourneyEvent event = new PaymentFailed("J1", "P1", "CARD_DECLINED",
				Instant.parse("2026-07-05T10:00:00Z"));

		JourneyEventProcessingResult result = processingService.process(event);

		assertEquals(JourneyEventProcessingStatus.PROCESSED, result.status());
		assertEquals(List.of(event), historyRepository.findRecentByJourney("P1", "J1", 10));
		assertEquals("P1", result.state().getPassengerId());
		assertEquals("J1", result.state().getJourneyId());
		assertEquals(JourneyStage.PAYMENT_ISSUE, result.state().getCurrentStage());
		assertEquals(PaymentStatus.FAILED, result.state().getPaymentStatus());
		assertEquals(1, result.signals().size());
		assertEquals(1, result.insights().size());
		assertEquals(List.of(), result.flightRetailInsights());
		assertEquals(1, result.suggestedActions().size());

		JourneySignal signal = result.signals().getFirst();
		assertEquals(JourneySignalType.PAYMENT_FRICTION_DETECTED, signal.signalType());
		assertEquals("P1", signal.passengerId());
		assertEquals("J1", signal.journeyId());
		assertEquals(JourneyEventType.PAYMENT_FAILED, signal.sourceEventType());
		assertEquals("Payment failed during checkout", signal.reason());
		assertEquals(1.0, signal.confidence());

		JourneyInsight insight = result.insights().getFirst();
		assertEquals(JourneyInsightType.PAYMENT_FRICTION, insight.type());
		assertEquals(BusinessImpactType.CONVERSION_RISK, insight.businessImpact());
		assertEquals(InsightSeverity.HIGH, insight.severity());
		assertEquals(signal.signalId(), insight.sourceSignalId());

		SuggestedAction action = result.suggestedActions().getFirst();
		assertEquals(SuggestedActionType.SUGGEST_ALTERNATIVE_PAYMENT_METHOD, action.actionType());
		assertEquals(insight.insightId(), action.sourceInsightId());
	}

	@Test
	void shouldProcessHistoryBasedSignalEndToEnd() {
		JourneyEvent productRemoved = new ProductRemovedFromBasket("J1", "P1", null,
				Instant.parse("2026-07-05T10:03:00Z"));
		processingService.process(productRemoved);
		JourneyEvent checkoutAbandoned = new CheckoutAbandoned("J1", "P1", "Passenger left checkout",
				Instant.parse("2026-07-05T10:05:00Z"));

		JourneyEventProcessingResult result = processingService.process(checkoutAbandoned);

		assertEquals(JourneyEventProcessingStatus.PROCESSED, result.status());
		assertEquals(List.of(productRemoved, checkoutAbandoned), historyRepository.findRecentByJourney("P1", "J1",
				10));
		JourneySignal priceSensitivitySignal = result.signals().stream()
				.filter(signal -> signal.signalType() == JourneySignalType.PRICE_SENSITIVITY_INCREASED)
				.findFirst()
				.orElseThrow();
		assertEquals("P1", priceSensitivitySignal.passengerId());
		assertEquals("J1", priceSensitivitySignal.journeyId());
		assertEquals(JourneyEventType.CHECKOUT_ABANDONED, priceSensitivitySignal.sourceEventType());
		assertEquals("Passenger removed a product from basket before abandoning checkout",
				priceSensitivitySignal.reason());
		assertEquals(0.8, priceSensitivitySignal.confidence());
		assertEquals(List.of(), result.insights());
		assertEquals(List.of(), result.suggestedActions());
	}

	@Test
	void shouldProcessEventWhenEventIdWasNotProcessedBefore() {
		JourneyEvent event = paymentFailed("evt_001");

		JourneyEventProcessingResult result = processingService.process(event);

		assertEquals(JourneyEventProcessingStatus.PROCESSED, result.status());
		assertEquals(List.of(event), historyRepository.findRecentByJourney("P1", "J1", 10));
		assertEquals(1, result.signals().size());
		assertEquals(1, result.insights().size());
		assertEquals(1, result.suggestedActions().size());
	}

	@Test
	void shouldSkipEventWhenEventIdWasAlreadyProcessed() {
		JourneyEvent event = paymentFailed("evt_001");
		processingService.process(event);

		JourneyEventProcessingResult duplicateResult = processingService.process(event);

		assertEquals(JourneyEventProcessingStatus.SKIPPED_DUPLICATE, duplicateResult.status());
		assertEquals(List.of(), duplicateResult.signals());
		assertEquals(List.of(), duplicateResult.insights());
		assertEquals(List.of(), duplicateResult.flightRetailInsights());
		assertEquals(List.of(), duplicateResult.suggestedActions());
	}

	@Test
	void shouldNotAppendDuplicateEventToHistory() {
		JourneyEvent event = paymentFailed("evt_001");
		processingService.process(event);

		processingService.process(event);

		assertEquals(List.of(event), historyRepository.findRecentByJourney("P1", "J1", 10));
	}

	@Test
	void shouldNotCreateDuplicateSignalsForSameEventId() {
		JourneyEvent event = paymentFailed("evt_001");
		processingService.process(event);

		processingService.process(event);

		assertEquals(1, signalRepository.findByJourneyId("J1").size());
	}

	@Test
	void shouldReturnSuggestedActionsFromJourneyEventProcessingResult() {
		JourneyEvent event = paymentFailed("evt_001");

		JourneyEventProcessingResult result = processingService.process(event);

		assertEquals(1, result.suggestedActions().size());
		SuggestedAction action = result.suggestedActions().getFirst();
		assertEquals("P1", action.passengerId());
		assertEquals("J1", action.journeyId());
		assertEquals(SuggestedActionType.SUGGEST_ALTERNATIVE_PAYMENT_METHOD, action.actionType());
		assertEquals(result.insights().getFirst().insightId(), action.sourceInsightId());
		assertEquals("Payment friction insight indicates checkout conversion risk.", action.reason());
	}

	@Test
	void shouldNotCreateSuggestedActionsForDuplicateEvent() {
		JourneyEvent event = paymentFailed("evt_001");
		processingService.process(event);

		processingService.process(event);

		assertEquals(1, actionRepository.findByPassengerIdAndJourneyId("P1", "J1").size());
	}

	@Test
	void shouldReturnFlightRetailInsightWhenThirdPaymentFailedOnSameFlightIsProcessed() {
		FlightContext flightContext = flightContext();
		processingService.process(paymentFailed("journey-001", "pax-001", "evt_001", flightContext,
				Instant.parse("2026-07-05T10:00:00Z")));
		processingService.process(paymentFailed("journey-002", "pax-002", "evt_002", flightContext,
				Instant.parse("2026-07-05T10:01:00Z")));

		JourneyEventProcessingResult result = processingService.process(paymentFailed("journey-003", "pax-003",
				"evt_003", flightContext, Instant.parse("2026-07-05T10:02:00Z")));

		assertEquals(1, result.flightRetailInsights().size());
		FlightRetailInsight insight = result.flightRetailInsights().getFirst();
		assertEquals(FlightRetailInsightType.HIGH_PAYMENT_FRICTION_ON_FLIGHT, insight.getType());
		assertEquals("EZY1234::2026-08-01", insight.getFlightKey());
		assertEquals("EZY1234", insight.getFlightNumber());
		assertEquals("LGW", insight.getOrigin());
		assertEquals("AMS", insight.getDestination());
		assertEquals(LocalDate.parse("2026-08-01"), insight.getDepartureDate());
		assertEquals(FlightRetailImpactType.CONVERSION_RISK, insight.getImpact());
		assertEquals(FlightRetailInsightSeverity.HIGH, insight.getSeverity());
		assertEquals(3, insight.getAffectedJourneyCount());
		assertEquals(1, flightRetailInsightRepository.findByFlightKey("EZY1234::2026-08-01").size());
		assertEquals(1, result.suggestedActions().size());
	}

	@Test
	void duplicateEventDoesNotCreateDuplicateJourneyInsightOrFlightRetailInsight() {
		FlightContext flightContext = flightContext();
		JourneyEvent event = paymentFailed("journey-001", "pax-001", "evt_001", flightContext,
				Instant.parse("2026-07-05T10:00:00Z"));
		processingService.process(event);

		processingService.process(event);

		assertEquals(1, journeyInsightRepository.findByFlightKey("EZY1234::2026-08-01").size());
		assertEquals(List.of(), flightRetailInsightRepository.findByFlightKey("EZY1234::2026-08-01"));
	}

	@Test
	void shouldMarkEventAsProcessedAfterSuccessfulProcessing() {
		JourneyEvent event = paymentFailed("evt_001");

		processingService.process(event);

		assertEquals(true, processedEventRepository.existsByEventId("evt_001"));
	}

	@Test
	void shouldRejectBlankEventId() {
		assertThrows(IllegalArgumentException.class, () ->
				new PaymentFailed("J1", "P1", "CARD_DECLINED", Instant.parse("2026-07-05T10:00:00Z"),
						" ", 1));
	}

	@Test
	void shouldRejectEventVersionLessThanOne() {
		assertThrows(IllegalArgumentException.class, () ->
				new PaymentFailed("J1", "P1", "CARD_DECLINED", Instant.parse("2026-07-05T10:00:00Z"),
						"evt_001", 0));
	}

	private JourneyEvent paymentFailed(String eventId) {
		return new PaymentFailed("J1", "P1", "CARD_DECLINED", Instant.parse("2026-07-05T10:00:00Z"),
				eventId, 1);
	}

	private JourneyEvent paymentFailed(String journeyId, String passengerId, String eventId,
			FlightContext flightContext, Instant occurredAt) {
		return new PaymentFailed(journeyId, passengerId, "CARD_DECLINED", flightContext, null, occurredAt,
				eventId, 1);
	}

	private FlightContext flightContext() {
		return new FlightContext("EZY1234", "LGW", "AMS", LocalDate.parse("2026-08-01"));
	}
}
