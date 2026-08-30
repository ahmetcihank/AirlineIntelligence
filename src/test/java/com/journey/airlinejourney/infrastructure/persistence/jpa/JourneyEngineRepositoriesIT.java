package com.journey.airlinejourney.infrastructure.persistence.jpa;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import com.journey.airlinejourney.domain.action.SuggestedAction;
import com.journey.airlinejourney.domain.action.SuggestedActionRepository;
import com.journey.airlinejourney.domain.action.SuggestedActionType;
import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsight;
import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsightRepository;
import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsightType;
import com.journey.airlinejourney.domain.insight.BusinessImpactType;
import com.journey.airlinejourney.domain.insight.InsightSeverity;
import com.journey.airlinejourney.domain.insight.JourneyInsight;
import com.journey.airlinejourney.domain.insight.JourneyInsightRepository;
import com.journey.airlinejourney.domain.insight.JourneyInsightType;
import com.journey.airlinejourney.domain.journey.Journey;
import com.journey.airlinejourney.domain.journey.JourneyRepository;
import com.journey.airlinejourney.domain.journeyevent.CheckoutAbandoned;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventHistoryRepository;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventType;
import com.journey.airlinejourney.domain.journeyevent.ProcessedJourneyEventRepository;
import com.journey.airlinejourney.domain.signal.JourneySignal;
import com.journey.airlinejourney.domain.signal.JourneySignalRepository;
import com.journey.airlinejourney.domain.signal.JourneySignalType;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class JourneyEngineRepositoriesIT extends AbstractPostgresIntegrationTest {

	@Autowired
	private JourneyRepository journeyRepository;
	@Autowired
	private JourneySignalRepository signalRepository;
	@Autowired
	private JourneyInsightRepository insightRepository;
	@Autowired
	private SuggestedActionRepository actionRepository;
	@Autowired
	private FlightRetailInsightRepository flightRetailInsightRepository;
	@Autowired
	private JourneyEventHistoryRepository eventHistoryRepository;
	@Autowired
	private ProcessedJourneyEventRepository processedEventRepository;

	private static final Instant WHEN = Instant.parse("2026-07-20T10:00:00Z");
	private static final LocalDate DEPARTURE = LocalDate.of(2026, 8, 1);

	@Test
	void persistsAndFindsSignalsByJourney() {
		JourneySignal signal = new JourneySignal("SIG-1", "P1", "J-SIG", JourneySignalType.PAYMENT_FRICTION_DETECTED,
				JourneyEventType.PAYMENT_FAILED, WHEN, 1.0, "Payment failed during checkout");

		signalRepository.save(signal);

		assertEquals(List.of(signal), signalRepository.findByJourneyId("J-SIG"));
	}

	@Test
	void persistsJourneyInsightAndFindsByFlightKey() {
		JourneyInsight insight = insight("INS-1", "P1", "J-INS", "FK-A");

		insightRepository.save(insight);

		assertEquals(List.of(insight), insightRepository.findByFlightKey("FK-A"));
	}

	@Test
	void findsInsightsByJourneyOrderedByDetectedAtAndScopedToThatJourney() {
		JourneyInsight later = insight("INS-BJ-2", "P1", "J-BY-JOURNEY", "FK-BJ-A", WHEN.plusSeconds(60));
		JourneyInsight earlier = insight("INS-BJ-1", "P1", "J-BY-JOURNEY", "FK-BJ-B", WHEN);
		insightRepository.save(later);
		insightRepository.save(earlier);
		// Same flight as one of them, different journey — must not be returned.
		insightRepository.save(insight("INS-BJ-3", "P2", "J-OTHER", "FK-BJ-A", WHEN));

		assertEquals(List.of(earlier, later), insightRepository.findByJourneyId("J-BY-JOURNEY"));
	}

	@Test
	void returnsNoInsightsForUnknownJourney() {
		assertTrue(insightRepository.findByJourneyId("J-DOES-NOT-EXIST").isEmpty());
	}

	@Test
	void countsDistinctJourneysByFlightKeyAndType() {
		insightRepository.save(insight("INS-C1", "P1", "J-C1", "FK-COUNT"));
		insightRepository.save(insight("INS-C2", "P2", "J-C2", "FK-COUNT"));
		insightRepository.save(insight("INS-C3", "P1", "J-C1", "FK-COUNT")); // same journey as C1

		assertEquals(2, insightRepository.countByFlightKeyAndType("FK-COUNT", JourneyInsightType.PAYMENT_FRICTION));
	}

	@Test
	void skipsPersistingInsightWithoutFlightKey() {
		JourneyInsight noFlightKey = new JourneyInsight("INS-NOFK", "P1", "J-NOFK", JourneyInsightType.PAYMENT_FRICTION,
				BusinessImpactType.CONVERSION_RISK, InsightSeverity.HIGH, "SIG-X", WHEN, "explanation");

		insightRepository.save(noFlightKey);

		assertTrue(insightRepository.findByFlightKey("FK-A").stream()
				.noneMatch(i -> i.insightId().equals("INS-NOFK")));
		assertEquals(0, insightRepository.countByFlightKeyAndType(null, JourneyInsightType.PAYMENT_FRICTION));
	}

	@Test
	void persistsAndFindsSuggestedActionsOrderedBySuggestedAt() {
		SuggestedAction later = action("ACT-2", Instant.parse("2026-07-20T10:05:00Z"));
		SuggestedAction earlier = action("ACT-1", Instant.parse("2026-07-20T10:00:00Z"));
		actionRepository.save(later);
		actionRepository.save(earlier);

		assertEquals(List.of(earlier, later), actionRepository.findByPassengerIdAndJourneyId("P1", "J-ACT"));
	}

	@Test
	void upsertsFlightRetailInsightByInsightId() {
		flightRetailInsightRepository.save(flightInsight("FRI-1", "FK-UPSERT", 3));
		flightRetailInsightRepository.save(flightInsight("FRI-1", "FK-UPSERT", 5)); // same id, updated count

		List<FlightRetailInsight> found = flightRetailInsightRepository.findByFlightKey("FK-UPSERT");
		assertEquals(1, found.size());
		assertEquals(5, found.get(0).getAffectedJourneyCount());
	}

	@Test
	void countsJourneysForOverview() {
		long before = journeyRepository.count();

		journeyRepository.save(Journey.start("J-OV-1", "P-OV-1", WHEN));
		journeyRepository.save(Journey.start("J-OV-2", "P-OV-2", WHEN));

		assertEquals(before + 2, journeyRepository.count());
	}

	@Test
	void countsSignalsBySignalTypeForOverview() {
		long before = signalRepository.countBySignalType(JourneySignalType.PRICE_SENSITIVITY_INCREASED);

		signalRepository.save(new JourneySignal("SIG-OV-1", "P1", "J-OV-SIG", JourneySignalType.PRICE_SENSITIVITY_INCREASED,
				JourneyEventType.OFFER_VIEWED, WHEN, 1.0, "reason"));
		signalRepository.save(new JourneySignal("SIG-OV-2", "P2", "J-OV-SIG2", JourneySignalType.PRICE_SENSITIVITY_INCREASED,
				JourneyEventType.OFFER_VIEWED, WHEN, 1.0, "reason"));

		assertEquals(before + 2, signalRepository.countBySignalType(JourneySignalType.PRICE_SENSITIVITY_INCREASED));
	}

	@Test
	void countsEventsByEventTypeForOverview() {
		long before = eventHistoryRepository.countByEventType(JourneyEventType.CHECKOUT_ABANDONED);

		eventHistoryRepository.append(new CheckoutAbandoned("J-OV-EVT", "P-OV-EVT", "left checkout", WHEN));

		assertEquals(before + 1, eventHistoryRepository.countByEventType(JourneyEventType.CHECKOUT_ABANDONED));
	}

	@Test
	void countsDistinctFlightKeysForOverview() {
		long before = flightRetailInsightRepository.countDistinctFlightKeys();

		flightRetailInsightRepository.save(flightInsight("FRI-D1", "FK-DISTINCT-A", 3));
		flightRetailInsightRepository.save(flightInsight("FRI-D2", "FK-DISTINCT-A", 4)); // same flight key
		flightRetailInsightRepository.save(flightInsight("FRI-D3", "FK-DISTINCT-B", 3));

		assertEquals(before + 2, flightRetailInsightRepository.countDistinctFlightKeys());
	}

	@Test
	void findsRecentFlightRisksNewestFirstWithinLimit() {
		Instant farFuture = Instant.parse("2999-01-01T00:00:00Z");
		flightRetailInsightRepository.save(new FlightRetailInsight("FRI-RECENT", "FK-RECENT", "PC1234", "SAW", "AMS",
				DEPARTURE, FlightRetailInsightType.HIGH_PAYMENT_FRICTION_ON_FLIGHT, 5, farFuture, "explanation"));

		List<FlightRetailInsight> recent = flightRetailInsightRepository.findRecent(5);

		assertTrue(recent.size() <= 5);
		assertEquals("FRI-RECENT", recent.get(0).getInsightId());
	}

	@Test
	void findsRecentJourneyActivityNewestFirstWithinLimit() {
		Instant farFuture = Instant.parse("2999-01-01T00:00:00Z");
		eventHistoryRepository.append(new CheckoutAbandoned("J-RECENT", "P-RECENT", "left checkout", farFuture));

		List<com.journey.airlinejourney.domain.journeyevent.JourneyEvent> recent = eventHistoryRepository.findRecent(6);

		assertTrue(recent.size() <= 6);
		assertEquals("J-RECENT", recent.get(0).getJourneyId());
	}

	@Test
	void tracksProcessedEventIdempotencyAcrossReads() {
		assertFalse(processedEventRepository.existsByEventId("EVT-IDEM"));

		processedEventRepository.markProcessed("EVT-IDEM");

		assertTrue(processedEventRepository.existsByEventId("EVT-IDEM"));
	}

	private JourneyInsight insight(String insightId, String passengerId, String journeyId, String flightKey) {
		return insight(insightId, passengerId, journeyId, flightKey, WHEN);
	}

	private JourneyInsight insight(String insightId, String passengerId, String journeyId, String flightKey,
			Instant detectedAt) {
		return new JourneyInsight(insightId, passengerId, journeyId, JourneyInsightType.PAYMENT_FRICTION,
				BusinessImpactType.CONVERSION_RISK, InsightSeverity.HIGH, "SIG-src", detectedAt, "explanation",
				flightKey, "PC1234", "SAW", "AMS", DEPARTURE);
	}

	private SuggestedAction action(String actionId, Instant suggestedAt) {
		return new SuggestedAction(actionId, "P1", "J-ACT", SuggestedActionType.SUGGEST_ALTERNATIVE_PAYMENT_METHOD,
				"INS-src", suggestedAt, "Payment friction indicates conversion risk");
	}

	private FlightRetailInsight flightInsight(String insightId, String flightKey, int affectedJourneyCount) {
		return new FlightRetailInsight(insightId, flightKey, "PC1234", "SAW", "AMS", DEPARTURE,
				FlightRetailInsightType.HIGH_PAYMENT_FRICTION_ON_FLIGHT, affectedJourneyCount, WHEN, "explanation");
	}
}
