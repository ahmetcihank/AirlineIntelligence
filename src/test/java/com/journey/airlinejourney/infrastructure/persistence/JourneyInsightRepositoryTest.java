package com.journey.airlinejourney.infrastructure.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.journey.airlinejourney.domain.insight.BusinessImpactType;
import com.journey.airlinejourney.domain.insight.InsightSeverity;
import com.journey.airlinejourney.domain.insight.JourneyInsight;
import com.journey.airlinejourney.domain.insight.JourneyInsightType;

class JourneyInsightRepositoryTest {

	private static final LocalDate DEPARTURE = LocalDate.of(2026, 9, 1);

	private InMemoryJourneyInsightRepository repository;

	@BeforeEach
	void setUp() {
		repository = new InMemoryJourneyInsightRepository();
	}

	@Test
	void shouldReturnInsightsForJourneyOrderedByDetectedAt() {
		JourneyInsight later = insight("INS-2", "J1", "FK-A", Instant.parse("2026-08-22T11:00:00Z"));
		JourneyInsight earlier = insight("INS-1", "J1", "FK-A", Instant.parse("2026-08-22T10:00:00Z"));
		repository.save(later);
		repository.save(earlier);

		assertEquals(List.of(earlier, later), repository.findByJourneyId("J1"));
	}

	@Test
	void shouldFindInsightsForJourneyAcrossDifferentFlightKeys() {
		JourneyInsight onFlightA = insight("INS-1", "J1", "FK-A", Instant.parse("2026-08-22T10:00:00Z"));
		JourneyInsight onFlightB = insight("INS-2", "J1", "FK-B", Instant.parse("2026-08-22T11:00:00Z"));
		repository.save(onFlightA);
		repository.save(onFlightB);

		assertEquals(List.of(onFlightA, onFlightB), repository.findByJourneyId("J1"));
	}

	@Test
	void shouldNotReturnInsightsOfOtherJourneysOnTheSameFlight() {
		JourneyInsight ownInsight = insight("INS-1", "J1", "FK-A", Instant.parse("2026-08-22T10:00:00Z"));
		repository.save(ownInsight);
		// Same flight, different journey — must not leak into the journey detail view.
		repository.save(insight("INS-2", "J2", "FK-A", Instant.parse("2026-08-22T10:30:00Z")));

		assertEquals(List.of(ownInsight), repository.findByJourneyId("J1"));
	}

	@Test
	void shouldReturnEmptyListForUnknownOrBlankJourneyId() {
		repository.save(insight("INS-1", "J1", "FK-A", Instant.parse("2026-08-22T10:00:00Z")));

		assertTrue(repository.findByJourneyId("does-not-exist").isEmpty());
		assertTrue(repository.findByJourneyId(null).isEmpty());
		assertTrue(repository.findByJourneyId(" ").isEmpty());
	}

	@Test
	void shouldNotReturnInsightsWithoutFlightKeyBecauseTheyAreNeverPersisted() {
		// Documents existing repository behaviour: save() drops insights that carry no flight key.
		JourneyInsight noFlightKey = new JourneyInsight("INS-NOFK", "P1", "J1", JourneyInsightType.PAYMENT_FRICTION,
				BusinessImpactType.CONVERSION_RISK, InsightSeverity.HIGH, "SIG-1",
				Instant.parse("2026-08-22T10:00:00Z"), "explanation");

		repository.save(noFlightKey);

		assertTrue(repository.findByJourneyId("J1").isEmpty());
	}

	private JourneyInsight insight(String insightId, String journeyId, String flightKey, Instant detectedAt) {
		return new JourneyInsight(insightId, "P1", journeyId, JourneyInsightType.PAYMENT_FRICTION,
				BusinessImpactType.CONVERSION_RISK, InsightSeverity.HIGH, "SIG-1", detectedAt, "explanation",
				flightKey, "TK2002", "IST", "LHR", DEPARTURE);
	}
}
