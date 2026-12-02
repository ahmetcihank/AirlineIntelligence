package com.journey.airlinejourney.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.journey.testsupport.EmptyObjectProvider;

import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsight;
import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsightType;
import com.journey.airlinejourney.domain.journey.Journey;
import com.journey.airlinejourney.domain.journeyevent.CheckoutAbandoned;
import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;
import com.journey.airlinejourney.domain.journeyevent.PaymentFailed;
import com.journey.airlinejourney.domain.signal.JourneySignal;
import com.journey.airlinejourney.domain.signal.JourneySignalType;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventType;
import com.journey.airlinejourney.infrastructure.persistence.InMemoryFlightRetailInsightRepository;
import com.journey.airlinejourney.infrastructure.persistence.InMemoryJourneyEventHistoryRepository;
import com.journey.airlinejourney.infrastructure.persistence.InMemoryJourneyRepository;
import com.journey.airlinejourney.infrastructure.persistence.InMemoryJourneySignalRepository;

class OverviewQueryServiceTest {

	private InMemoryJourneyRepository journeyRepository;
	private InMemoryJourneySignalRepository signalRepository;
	private InMemoryJourneyEventHistoryRepository eventHistoryRepository;
	private InMemoryFlightRetailInsightRepository flightRetailInsightRepository;
	private OverviewQueryService queryService;

	@BeforeEach
	void setUp() {
		journeyRepository = new InMemoryJourneyRepository();
		signalRepository = new InMemoryJourneySignalRepository();
		eventHistoryRepository = new InMemoryJourneyEventHistoryRepository();
		flightRetailInsightRepository = new InMemoryFlightRetailInsightRepository();
		queryService = new OverviewQueryService(journeyRepository, signalRepository, eventHistoryRepository,
				flightRetailInsightRepository, EmptyObjectProvider.empty());
	}

	@Test
	void shouldCountActiveJourneysFromPersistedJourneys() {
		journeyRepository.save(Journey.start("J1", "P1", Instant.parse("2026-08-22T10:00:00Z")));
		journeyRepository.save(Journey.start("J2", "P2", Instant.parse("2026-08-22T10:01:00Z")));
		journeyRepository.save(Journey.start("J3", "P3", Instant.parse("2026-08-22T10:02:00Z")));

		assertEquals(3, queryService.getOverview().activeJourneys());
	}

	@Test
	void shouldCountPaymentFrictionFromPersistedSignalsOnly() {
		signalRepository.save(signal("J1", JourneySignalType.PAYMENT_FRICTION_DETECTED));
		signalRepository.save(signal("J2", JourneySignalType.PAYMENT_FRICTION_DETECTED));
		// Signals of other types must not be counted as payment friction.
		signalRepository.save(signal("J3", JourneySignalType.BASKET_ABANDONMENT_DETECTED));
		signalRepository.save(signal("J4", JourneySignalType.PRICE_SENSITIVITY_INCREASED));

		assertEquals(2, queryService.getOverview().paymentFriction());
	}

	@Test
	void shouldCountCheckoutAbandonmentsFromPersistedEventsOnly() {
		eventHistoryRepository.append(checkoutAbandoned("J1", "2026-08-22T10:00:00Z"));
		eventHistoryRepository.append(checkoutAbandoned("J2", "2026-08-22T10:01:00Z"));
		// Events of other types must not be counted.
		eventHistoryRepository.append(paymentFailed("J3", "2026-08-22T10:02:00Z"));

		assertEquals(2, queryService.getOverview().checkoutAbandonments());
	}

	@Test
	void shouldCountDistinctFlightsAtRisk() {
		// Two insights for the same flight must count once.
		flightRetailInsightRepository.save(insight("TK1987::2026-09-01", Instant.parse("2026-08-22T10:00:00Z")));
		flightRetailInsightRepository.save(insight("TK1987::2026-09-01", Instant.parse("2026-08-22T11:00:00Z")));
		flightRetailInsightRepository.save(insight("PC1234::2026-09-02", Instant.parse("2026-08-22T12:00:00Z")));

		assertEquals(2, queryService.getOverview().flightsAtRisk());
	}

	@Test
	void shouldLimitRecentFlightRisksToFiveOrderedNewestFirst() {
		for (int i = 0; i < 7; i++) {
			flightRetailInsightRepository.save(
					insight("FLIGHT-" + i + "::2026-09-01", Instant.parse("2026-08-22T10:0" + i + ":00Z")));
		}

		List<FlightRetailInsight> risks = queryService.getOverview().recentFlightRisks();

		assertEquals(OverviewQueryService.RECENT_FLIGHT_RISK_LIMIT, risks.size());
		assertEquals("FLIGHT-6::2026-09-01", risks.get(0).getFlightKey());
		assertEquals("FLIGHT-2::2026-09-01", risks.get(4).getFlightKey());
	}

	@Test
	void shouldLimitRecentJourneyActivityToSixOrderedByOccurredAtDescending() {
		for (int i = 0; i < 8; i++) {
			eventHistoryRepository.append(paymentFailed("J" + i, "2026-08-22T10:0" + i + ":00Z"));
		}

		List<JourneyEvent> activity = queryService.getOverview().recentJourneyActivity();

		assertEquals(OverviewQueryService.RECENT_JOURNEY_ACTIVITY_LIMIT, activity.size());
		assertEquals("J7", activity.get(0).getJourneyId());
		assertEquals(JourneyEventType.PAYMENT_FAILED, activity.get(0).getType());
		assertEquals("J2", activity.get(5).getJourneyId());
	}

	@Test
	void shouldReturnZeroCountsAndEmptyListsWhenNothingPersisted() {
		OverviewSummary summary = queryService.getOverview();

		assertEquals(0, summary.activeJourneys());
		assertEquals(0, summary.paymentFriction());
		assertEquals(0, summary.checkoutAbandonments());
		assertEquals(0, summary.flightsAtRisk());
		assertTrue(summary.recentFlightRisks().isEmpty());
		assertTrue(summary.recentJourneyActivity().isEmpty());
	}

	private JourneySignal signal(String journeyId, JourneySignalType signalType) {
		return new JourneySignal(UUID.randomUUID().toString(), "P-" + journeyId, journeyId, signalType,
				JourneyEventType.PAYMENT_FAILED, Instant.parse("2026-08-22T10:00:00Z"), 0.9, "reason");
	}

	private JourneyEvent checkoutAbandoned(String journeyId, String occurredAt) {
		return new CheckoutAbandoned(journeyId, "P-" + journeyId, "Passenger left checkout", Instant.parse(occurredAt));
	}

	private JourneyEvent paymentFailed(String journeyId, String occurredAt) {
		return new PaymentFailed(journeyId, "P-" + journeyId, "CARD_DECLINED", Instant.parse(occurredAt));
	}

	private FlightRetailInsight insight(String flightKey, Instant detectedAt) {
		return new FlightRetailInsight(
				UUID.randomUUID().toString(),
				flightKey,
				"TK1987",
				"IST",
				"JFK",
				LocalDate.parse("2026-09-01"),
				FlightRetailInsightType.HIGH_PAYMENT_FRICTION_ON_FLIGHT,
				5,
				detectedAt,
				"Payment friction detected across multiple journeys on this flight."
		);
	}}
