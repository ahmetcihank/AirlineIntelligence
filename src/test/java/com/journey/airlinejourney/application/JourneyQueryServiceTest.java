package com.journey.airlinejourney.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.journey.testsupport.EmptyObjectProvider;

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
import com.journey.airlinejourney.infrastructure.persistence.InMemoryJourneyEventHistoryRepository;
import com.journey.airlinejourney.infrastructure.persistence.InMemoryJourneyInsightRepository;
import com.journey.airlinejourney.infrastructure.persistence.InMemoryJourneyRepository;
import com.journey.airlinejourney.infrastructure.persistence.InMemoryJourneySignalRepository;
import com.journey.airlinejourney.infrastructure.persistence.InMemorySuggestedActionRepository;

class JourneyQueryServiceTest {

	private static final LocalDate DEPARTURE = LocalDate.of(2026, 8, 15);
	private static final Instant SEARCHED_AT = Instant.parse("2026-08-23T18:10:00Z");
	private static final Instant FAILED_AT = Instant.parse("2026-08-23T18:20:00Z");

	private InMemoryJourneyRepository journeyRepository;
	private InMemoryJourneyEventHistoryRepository eventHistoryRepository;
	private InMemoryJourneySignalRepository signalRepository;
	private InMemoryJourneyInsightRepository insightRepository;
	private InMemorySuggestedActionRepository suggestedActionRepository;
	private JourneyQueryService queryService;

	@BeforeEach
	void setUp() {
		journeyRepository = new InMemoryJourneyRepository();
		eventHistoryRepository = new InMemoryJourneyEventHistoryRepository();
		signalRepository = new InMemoryJourneySignalRepository();
		insightRepository = new InMemoryJourneyInsightRepository();
		suggestedActionRepository = new InMemorySuggestedActionRepository();
		queryService = new JourneyQueryService(journeyRepository, eventHistoryRepository, signalRepository,
				insightRepository, suggestedActionRepository, EmptyObjectProvider.empty());
	}

	// GET /journeys

	@Test
	void shouldReturnSummariesMostRecentlyUpdatedFirst() {
		journeyRepository.save(Journey.start("J1", "P1", Instant.parse("2026-08-23T10:00:00Z")));
		journeyRepository.save(Journey.start("J2", "P2", Instant.parse("2026-08-23T12:00:00Z")));
		journeyRepository.save(Journey.start("J3", "P3", Instant.parse("2026-08-23T11:00:00Z")));

		List<String> journeyIds = queryService.listJourneys().stream().map(JourneySummary::journeyId).toList();

		assertEquals(List.of("J2", "J3", "J1"), journeyIds);
	}

	@Test
	void shouldMapSummaryFieldsFromPersistedJourneyState() {
		journeyRepository.save(paymentIssueJourney());

		JourneySummary summary = queryService.listJourneys().get(0);

		assertEquals("journey-TK2002-101", summary.journeyId());
		assertEquals("pax-TK2002-101", summary.passengerId());
		assertEquals(JourneyStage.PAYMENT_ISSUE, summary.journeyStage());
		assertEquals(JourneyEventType.PAYMENT_FAILED, summary.lastEventType());
		assertEquals("TK2002::2026-08-15", summary.flightKey());
		assertEquals(FAILED_AT, summary.lastUpdatedAt());
	}

	@Test
	void shouldReturnNullFlightKeyAndLastEventTypeWhenNotYetKnown() {
		// A journey that has not applied an event and has no flight context at all.
		journeyRepository.save(Journey.start("J1", "P1", SEARCHED_AT));

		JourneySummary summary = queryService.listJourneys().get(0);

		assertNull(summary.lastEventType());
		assertNull(summary.flightKey());
	}

	@Test
	void shouldReturnNullFlightKeyWhenFlightNumberIsUnknown() {
		// A search-only journey has origin/destination/date but no flight number, so no flight key.
		journeyRepository.save(Journey.startFromSearch(
				new FlightSearched("J1", "P1", "IST", "LHR", DEPARTURE, SEARCHED_AT)));

		assertNull(queryService.listJourneys().get(0).flightKey());
	}

	@Test
	void shouldReturnEmptyListWhenNoJourneysExist() {
		assertTrue(queryService.listJourneys().isEmpty());
	}

	@Test
	void shouldNotLoadChildDataForTheListEndpoint() {
		journeyRepository.save(paymentIssueJourney());
		signalRepository.save(signal("SIG-1", FAILED_AT));
		insightRepository.save(insight("INS-1", FAILED_AT));
		suggestedActionRepository.save(action("ACT-1", FAILED_AT));

		// The summary read model exposes no child collections at all — nothing to leak into the list.
		List<JourneySummary> summaries = queryService.listJourneys();

		assertEquals(1, summaries.size());
		assertEquals("journey-TK2002-101", summaries.get(0).journeyId());
	}

	// GET /journeys/{journeyId}

	@Test
	void shouldReturnEmptyOptionalForUnknownJourney() {
		assertEquals(Optional.empty(), queryService.findJourneyDetail("does-not-exist"));
	}

	@Test
	void shouldReturnEmptyOptionalForBlankJourneyId() {
		assertEquals(Optional.empty(), queryService.findJourneyDetail(null));
		assertEquals(Optional.empty(), queryService.findJourneyDetail(" "));
	}

	@Test
	void shouldNotCreateAJourneyWhenLookingUpAnUnknownId() {
		queryService.findJourneyDetail("does-not-exist");

		assertEquals(0, journeyRepository.count());
	}

	@Test
	void shouldExposePersistedStateAndContext() {
		journeyRepository.save(paymentIssueJourney());

		Journey journey = queryService.findJourneyDetail("journey-TK2002-101").orElseThrow().journey();

		assertEquals(JourneyStage.PAYMENT_ISSUE, journey.getCurrentStage());
		assertEquals(BasketStatus.EMPTY, journey.getBasketStatus());
		assertEquals(PaymentStatus.FAILED, journey.getPaymentStatus());
		assertEquals(BookingStatus.NOT_BOOKED, journey.getBookingStatus());
		assertEquals(JourneyEventType.PAYMENT_FAILED, journey.getLastEventType());
		assertEquals(FAILED_AT, journey.getLastEventTime());
		assertEquals(SEARCHED_AT, journey.getStartedAt());

		FlightContext flight = journey.getFlightContext().orElseThrow();
		assertEquals("TK2002", flight.flightNumber());
		assertEquals("IST", flight.origin());
		assertEquals("LHR", flight.destination());
		assertEquals(DEPARTURE, flight.departureDate());
		assertEquals(SalesChannel.WEB, journey.getChannelContext().orElseThrow().salesChannel());
	}

	@Test
	void shouldReturnEventHistoryOldestFirst() {
		journeyRepository.save(paymentIssueJourney());
		eventHistoryRepository.append(paymentFailedEvent("evt-2", FAILED_AT));
		eventHistoryRepository.append(flightSearchedEvent("evt-1", SEARCHED_AT));

		List<JourneyEvent> events = queryService.findJourneyDetail("journey-TK2002-101").orElseThrow().events();

		assertEquals(List.of(JourneyEventType.FLIGHT_SEARCHED, JourneyEventType.PAYMENT_FAILED),
				events.stream().map(JourneyEvent::getType).toList());
	}

	@Test
	void shouldCapEventHistoryAtMaxEventHistoryKeepingTheMostRecent() {
		journeyRepository.save(paymentIssueJourney());
		int total = JourneyQueryService.MAX_EVENT_HISTORY + 10;
		for (int i = 0; i < total; i++) {
			eventHistoryRepository.append(paymentFailedEvent("evt-" + i, SEARCHED_AT.plusSeconds(i)));
		}

		List<JourneyEvent> events = queryService.findJourneyDetail("journey-TK2002-101").orElseThrow().events();

		assertEquals(JourneyQueryService.MAX_EVENT_HISTORY, events.size());
		// Oldest 10 dropped; the window is still oldest-first among itself.
		assertEquals(SEARCHED_AT.plusSeconds(10), events.get(0).getOccurredAt());
		assertEquals(SEARCHED_AT.plusSeconds(total - 1L), events.get(events.size() - 1).getOccurredAt());
	}

	@Test
	void shouldReturnPersistedSignalsOrderedByDetectedAt() {
		journeyRepository.save(paymentIssueJourney());
		JourneySignal later = signal("SIG-2", FAILED_AT);
		JourneySignal earlier = signal("SIG-1", SEARCHED_AT);
		signalRepository.save(later);
		signalRepository.save(earlier);

		List<JourneySignal> signals = queryService.findJourneyDetail("journey-TK2002-101").orElseThrow().signals();

		assertEquals(List.of(earlier, later), signals);
	}

	@Test
	void shouldReturnOnlyOwnInsightsNotThoseOfOtherJourneysOnTheSameFlight() {
		journeyRepository.save(paymentIssueJourney());
		JourneyInsight own = insight("INS-1", FAILED_AT);
		insightRepository.save(own);
		insightRepository.save(new JourneyInsight("INS-OTHER", "pax-other", "journey-other",
				JourneyInsightType.PAYMENT_FRICTION, BusinessImpactType.CONVERSION_RISK, InsightSeverity.HIGH,
				"SIG-X", FAILED_AT, "explanation", "TK2002::2026-08-15", "TK2002", "IST", "LHR", DEPARTURE));

		List<JourneyInsight> insights = queryService.findJourneyDetail("journey-TK2002-101").orElseThrow().insights();

		assertEquals(List.of(own), insights);
	}

	@Test
	void shouldReturnPersistedSuggestedActions() {
		journeyRepository.save(paymentIssueJourney());
		SuggestedAction action = action("ACT-1", FAILED_AT);
		suggestedActionRepository.save(action);
		// A different journey's action must not leak in.
		suggestedActionRepository.save(new SuggestedAction("ACT-OTHER", "pax-other", "journey-other",
				SuggestedActionType.SUGGEST_ALTERNATIVE_PAYMENT_METHOD, "INS-X", FAILED_AT, "reason"));

		JourneyDetail detail = queryService.findJourneyDetail("journey-TK2002-101").orElseThrow();

		assertEquals(List.of(action), detail.suggestedActions());
	}

	@Test
	void shouldReturnEmptyCollectionsWhenNoChildDataIsPersisted() {
		journeyRepository.save(paymentIssueJourney());

		JourneyDetail detail = queryService.findJourneyDetail("journey-TK2002-101").orElseThrow();

		assertTrue(detail.events().isEmpty());
		assertTrue(detail.signals().isEmpty());
		assertTrue(detail.insights().isEmpty());
		assertTrue(detail.suggestedActions().isEmpty());
	}

	@Test
	void shouldNotMutatePersistedStateWhenReadingDetail() {
		journeyRepository.save(paymentIssueJourney());

		queryService.findJourneyDetail("journey-TK2002-101");

		Journey reloaded = journeyRepository.findByJourneyId("journey-TK2002-101").orElseThrow();
		assertEquals(JourneyStage.PAYMENT_ISSUE, reloaded.getCurrentStage());
		assertEquals(FAILED_AT, reloaded.getUpdatedAt());
		assertEquals(1, journeyRepository.count());
	}

	// Fixtures

	private Journey paymentIssueJourney() {
		Journey journey = Journey.startFromSearch(
				new FlightSearched("journey-TK2002-101", "pax-TK2002-101", "IST", "LHR", DEPARTURE, SEARCHED_AT));
		journey.apply(paymentFailedEvent("evt-2", FAILED_AT));
		return journey;
	}

	private JourneyEvent flightSearchedEvent(String eventId, Instant occurredAt) {
		return new FlightSearched("journey-TK2002-101", "pax-TK2002-101",
				new FlightContext("TK2002", "IST", "LHR", DEPARTURE), new ChannelContext(SalesChannel.WEB),
				occurredAt, eventId, 1);
	}

	private JourneyEvent paymentFailedEvent(String eventId, Instant occurredAt) {
		return new PaymentFailed("journey-TK2002-101", "pax-TK2002-101", "CARD_DECLINED",
				new FlightContext("TK2002", "IST", "LHR", DEPARTURE), new ChannelContext(SalesChannel.WEB),
				occurredAt, eventId, 1);
	}

	private JourneySignal signal(String signalId, Instant detectedAt) {
		return new JourneySignal(signalId, "pax-TK2002-101", "journey-TK2002-101",
				JourneySignalType.PAYMENT_FRICTION_DETECTED, JourneyEventType.PAYMENT_FAILED, detectedAt, 0.9,
				"Payment failed during checkout");
	}

	private JourneyInsight insight(String insightId, Instant detectedAt) {
		return new JourneyInsight(insightId, "pax-TK2002-101", "journey-TK2002-101",
				JourneyInsightType.PAYMENT_FRICTION, BusinessImpactType.CONVERSION_RISK, InsightSeverity.HIGH,
				"SIG-1", detectedAt, "explanation", "TK2002::2026-08-15", "TK2002", "IST", "LHR", DEPARTURE);
	}

	private SuggestedAction action(String actionId, Instant suggestedAt) {
		return new SuggestedAction(actionId, "pax-TK2002-101", "journey-TK2002-101",
				SuggestedActionType.SUGGEST_ALTERNATIVE_PAYMENT_METHOD, "INS-1", suggestedAt,
				"Payment friction indicates conversion risk");
	}
}
