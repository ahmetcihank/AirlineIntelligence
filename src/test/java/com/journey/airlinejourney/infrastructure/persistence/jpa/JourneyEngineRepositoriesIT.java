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
import com.journey.airlinejourney.domain.journeyevent.JourneyEventType;
import com.journey.airlinejourney.domain.journeyevent.ProcessedJourneyEventRepository;
import com.journey.airlinejourney.domain.signal.JourneySignal;
import com.journey.airlinejourney.domain.signal.JourneySignalRepository;
import com.journey.airlinejourney.domain.signal.JourneySignalType;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class JourneyEngineRepositoriesIT extends AbstractPostgresIntegrationTest {

	@Autowired
	private JourneySignalRepository signalRepository;
	@Autowired
	private JourneyInsightRepository insightRepository;
	@Autowired
	private SuggestedActionRepository actionRepository;
	@Autowired
	private FlightRetailInsightRepository flightRetailInsightRepository;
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
	void tracksProcessedEventIdempotencyAcrossReads() {
		assertFalse(processedEventRepository.existsByEventId("EVT-IDEM"));

		processedEventRepository.markProcessed("EVT-IDEM");

		assertTrue(processedEventRepository.existsByEventId("EVT-IDEM"));
	}

	private JourneyInsight insight(String insightId, String passengerId, String journeyId, String flightKey) {
		return new JourneyInsight(insightId, passengerId, journeyId, JourneyInsightType.PAYMENT_FRICTION,
				BusinessImpactType.CONVERSION_RISK, InsightSeverity.HIGH, "SIG-src", WHEN, "explanation",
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
