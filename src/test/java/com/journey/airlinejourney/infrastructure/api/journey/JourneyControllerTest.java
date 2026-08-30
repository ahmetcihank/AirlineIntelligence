package com.journey.airlinejourney.infrastructure.api.journey;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.journey.airlinejourney.application.JourneyDetail;
import com.journey.airlinejourney.application.JourneyQueryService;
import com.journey.airlinejourney.application.JourneySummary;
import com.journey.airlinejourney.domain.action.SuggestedAction;
import com.journey.airlinejourney.domain.action.SuggestedActionType;
import com.journey.airlinejourney.domain.insight.BusinessImpactType;
import com.journey.airlinejourney.domain.insight.InsightSeverity;
import com.journey.airlinejourney.domain.insight.JourneyInsight;
import com.journey.airlinejourney.domain.insight.JourneyInsightType;
import com.journey.airlinejourney.domain.journey.Journey;
import com.journey.airlinejourney.domain.journey.JourneyStage;
import com.journey.airlinejourney.domain.journeyevent.ChannelContext;
import com.journey.airlinejourney.domain.journeyevent.FlightContext;
import com.journey.airlinejourney.domain.journeyevent.FlightSearched;
import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventType;
import com.journey.airlinejourney.domain.journeyevent.PaymentFailed;
import com.journey.airlinejourney.domain.journeyevent.SalesChannel;
import com.journey.airlinejourney.domain.journeystate.BasketStatus;
import com.journey.airlinejourney.domain.journeystate.BookingStatus;
import com.journey.airlinejourney.domain.journeystate.PaymentStatus;
import com.journey.airlinejourney.domain.signal.JourneySignal;
import com.journey.airlinejourney.domain.signal.JourneySignalType;

class JourneyControllerTest {

	private static final String JOURNEY_ID = "journey-TK2002-101";
	private static final String PASSENGER_ID = "pax-TK2002-101";
	private static final String FLIGHT_KEY = "TK2002::2026-08-15";
	private static final LocalDate DEPARTURE = LocalDate.of(2026, 8, 15);
	private static final Instant SEARCHED_AT = Instant.parse("2026-08-23T18:10:00Z");
	private static final Instant FAILED_AT = Instant.parse("2026-08-23T18:20:00Z");

	private JourneyQueryService queryService;
	private JourneyController controller;

	@BeforeEach
	void setUp() {
		queryService = mock(JourneyQueryService.class);
		controller = new JourneyController(queryService);
	}

	@Test
	void shouldMapSummariesToListResponsePreservingOrder() {
		JourneySummary newer = new JourneySummary("J2", "P2", JourneyStage.PAYMENT_ISSUE,
				JourneyEventType.PAYMENT_FAILED, FLIGHT_KEY, FAILED_AT);
		JourneySummary older = new JourneySummary("J1", "P1", JourneyStage.SEARCHING,
				JourneyEventType.FLIGHT_SEARCHED, null, SEARCHED_AT);
		when(queryService.listJourneys()).thenReturn(List.of(newer, older));

		ResponseEntity<List<JourneySummaryResponse>> responseEntity = controller.listJourneys();

		assertEquals(HttpStatus.OK, responseEntity.getStatusCode());
		List<JourneySummaryResponse> body = responseEntity.getBody();
		assertEquals(2, body.size());

		JourneySummaryResponse first = body.get(0);
		assertEquals("J2", first.journeyId());
		assertEquals("P2", first.passengerId());
		assertEquals(JourneyStage.PAYMENT_ISSUE, first.journeyStage());
		assertEquals(JourneyEventType.PAYMENT_FAILED, first.lastEventType());
		assertEquals(FLIGHT_KEY, first.flightKey());
		assertEquals(FAILED_AT, first.lastUpdatedAt());

		assertEquals("J1", body.get(1).journeyId());
		assertNull(body.get(1).flightKey());
	}

	@Test
	void shouldReturnEmptyListWhenNoJourneysExist() {
		when(queryService.listJourneys()).thenReturn(List.of());

		ResponseEntity<List<JourneySummaryResponse>> responseEntity = controller.listJourneys();

		assertEquals(HttpStatus.OK, responseEntity.getStatusCode());
		assertTrue(responseEntity.getBody().isEmpty());
	}

	@Test
	void shouldMapDetailToResponse() {
		when(queryService.findJourneyDetail(JOURNEY_ID)).thenReturn(Optional.of(fullDetail()));

		ResponseEntity<JourneyDetailResponse> responseEntity = controller.getJourney(JOURNEY_ID);

		assertEquals(HttpStatus.OK, responseEntity.getStatusCode());
		JourneyDetailResponse response = responseEntity.getBody();
		assertEquals(JOURNEY_ID, response.journeyId());
		assertEquals(PASSENGER_ID, response.passengerId());

		JourneyStateResponse state = response.state();
		assertEquals(JourneyStage.PAYMENT_ISSUE, state.journeyStage());
		assertEquals(BasketStatus.EMPTY, state.basketStatus());
		assertEquals(PaymentStatus.FAILED, state.paymentStatus());
		assertEquals(BookingStatus.NOT_BOOKED, state.bookingStatus());
		assertEquals(JourneyEventType.PAYMENT_FAILED, state.lastEventType());
		assertEquals(FAILED_AT, state.lastEventTime());
		assertEquals(SEARCHED_AT, state.startedAt());
		assertEquals(FAILED_AT, state.lastUpdatedAt());

		JourneyContextResponse context = response.context();
		assertEquals(FLIGHT_KEY, context.flightKey());
		assertEquals("TK2002", context.flightNumber());
		assertEquals("IST", context.origin());
		assertEquals("LHR", context.destination());
		assertEquals(DEPARTURE, context.departureDate());
		assertEquals(SalesChannel.WEB, context.salesChannel());

		assertEquals(1, response.events().size());
		JourneyEventResponse event = response.events().get(0);
		assertEquals("evt-1", event.eventId());
		assertEquals(JourneyEventType.PAYMENT_FAILED, event.eventType());
		assertEquals(FAILED_AT, event.occurredAt());

		assertEquals(1, response.signals().size());
		JourneySignalResponse signal = response.signals().get(0);
		assertEquals("SIG-1", signal.signalId());
		assertEquals(JourneySignalType.PAYMENT_FRICTION_DETECTED, signal.signalType());
		assertEquals(JourneyEventType.PAYMENT_FAILED, signal.sourceEventType());
		assertEquals(FAILED_AT, signal.detectedAt());
		assertEquals(0.9, signal.confidence());
		assertEquals("Payment failed during checkout", signal.reason());

		assertEquals(1, response.insights().size());
		JourneyInsightResponse insight = response.insights().get(0);
		assertEquals("INS-1", insight.insightId());
		assertEquals(JourneyInsightType.PAYMENT_FRICTION, insight.type());
		assertEquals(BusinessImpactType.CONVERSION_RISK, insight.businessImpact());
		assertEquals(InsightSeverity.HIGH, insight.severity());
		assertEquals("SIG-1", insight.sourceSignalId());
		assertEquals(FLIGHT_KEY, insight.flightKey());

		assertEquals(1, response.suggestedActions().size());
		SuggestedActionResponse action = response.suggestedActions().get(0);
		assertEquals("ACT-1", action.actionId());
		assertEquals(SuggestedActionType.SUGGEST_ALTERNATIVE_PAYMENT_METHOD, action.actionType());
		assertEquals("INS-1", action.sourceInsightId());
		assertEquals(FAILED_AT, action.suggestedAt());
	}

	@Test
	void shouldReturnEmptyCollectionsWhenNoChildDataIsPersisted() {
		JourneyDetail detail = new JourneyDetail(paymentIssueJourney(), List.of(), List.of(), List.of(), List.of());
		when(queryService.findJourneyDetail(JOURNEY_ID)).thenReturn(Optional.of(detail));

		JourneyDetailResponse response = controller.getJourney(JOURNEY_ID).getBody();

		assertTrue(response.events().isEmpty());
		assertTrue(response.signals().isEmpty());
		assertTrue(response.insights().isEmpty());
		assertTrue(response.suggestedActions().isEmpty());
	}

	@Test
	void shouldReturnNullContextFieldsWhenJourneyHasNoContextYet() {
		JourneyDetail detail = new JourneyDetail(Journey.start(JOURNEY_ID, PASSENGER_ID, SEARCHED_AT),
				List.of(), List.of(), List.of(), List.of());
		when(queryService.findJourneyDetail(JOURNEY_ID)).thenReturn(Optional.of(detail));

		JourneyContextResponse context = controller.getJourney(JOURNEY_ID).getBody().context();

		assertNull(context.flightKey());
		assertNull(context.flightNumber());
		assertNull(context.origin());
		assertNull(context.destination());
		assertNull(context.departureDate());
		assertNull(context.salesChannel());
	}

	@Test
	void shouldReturnNullFlightKeyWhenFlightNumberIsUnknown() {
		Journey searchOnly = Journey.startFromSearch(
				new FlightSearched(JOURNEY_ID, PASSENGER_ID, "IST", "LHR", DEPARTURE, SEARCHED_AT));
		when(queryService.findJourneyDetail(JOURNEY_ID))
				.thenReturn(Optional.of(new JourneyDetail(searchOnly, List.of(), List.of(), List.of(), List.of())));

		JourneyContextResponse context = controller.getJourney(JOURNEY_ID).getBody().context();

		assertNull(context.flightKey());
		assertEquals("IST", context.origin());
		assertEquals(DEPARTURE, context.departureDate());
	}

	@Test
	void shouldReturnNotFoundWithEmptyBodyForUnknownJourney() {
		when(queryService.findJourneyDetail("does-not-exist")).thenReturn(Optional.empty());

		ResponseEntity<JourneyDetailResponse> responseEntity = controller.getJourney("does-not-exist");

		assertEquals(HttpStatus.NOT_FOUND, responseEntity.getStatusCode());
		assertNull(responseEntity.getBody());
	}

	// Fixtures

	private JourneyDetail fullDetail() {
		JourneyEvent event = new PaymentFailed(JOURNEY_ID, PASSENGER_ID, "CARD_DECLINED", null, null,
				FAILED_AT, "evt-1", 1);
		JourneySignal signal = new JourneySignal("SIG-1", PASSENGER_ID, JOURNEY_ID,
				JourneySignalType.PAYMENT_FRICTION_DETECTED, JourneyEventType.PAYMENT_FAILED, FAILED_AT, 0.9,
				"Payment failed during checkout");
		JourneyInsight insight = new JourneyInsight("INS-1", PASSENGER_ID, JOURNEY_ID,
				JourneyInsightType.PAYMENT_FRICTION, BusinessImpactType.CONVERSION_RISK, InsightSeverity.HIGH,
				"SIG-1", FAILED_AT, "explanation", FLIGHT_KEY, "TK2002", "IST", "LHR", DEPARTURE);
		SuggestedAction action = new SuggestedAction("ACT-1", PASSENGER_ID, JOURNEY_ID,
				SuggestedActionType.SUGGEST_ALTERNATIVE_PAYMENT_METHOD, "INS-1", FAILED_AT,
				"Payment friction indicates conversion risk");

		return new JourneyDetail(paymentIssueJourney(), List.of(event), List.of(signal), List.of(insight),
				List.of(action));
	}

	private Journey paymentIssueJourney() {
		Journey journey = Journey.startFromSearch(
				new FlightSearched(JOURNEY_ID, PASSENGER_ID, "IST", "LHR", DEPARTURE, SEARCHED_AT));
		journey.apply(new PaymentFailed(JOURNEY_ID, PASSENGER_ID, "CARD_DECLINED",
				new FlightContext("TK2002", "IST", "LHR", DEPARTURE), new ChannelContext(SalesChannel.WEB),
				FAILED_AT, "evt-1", 1));
		return journey;
	}
}
