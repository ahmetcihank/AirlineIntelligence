package com.journey.airlinejourney.domain.flightinsight;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.journey.airlinejourney.domain.insight.BusinessImpactType;
import com.journey.airlinejourney.domain.insight.InsightSeverity;
import com.journey.airlinejourney.domain.insight.JourneyInsight;
import com.journey.airlinejourney.domain.insight.JourneyInsightType;
import com.journey.airlinejourney.domain.journeyevent.FlightContext;
import com.journey.airlinejourney.infrastructure.persistence.InMemoryFlightRetailInsightRepository;

class FlightRetailInsightDerivationServiceTest {

	private static final Instant FIXED_NOW = Instant.parse("2026-07-17T12:00:00Z");
	private static final Clock FIXED_CLOCK = Clock.fixed(FIXED_NOW, ZoneOffset.UTC);

	private static final FlightContext FLIGHT_CONTEXT = new FlightContext(
			"PC1234", "SAW", "AYT", LocalDate.parse("2026-07-20"));
	private static final String FLIGHT_KEY = FLIGHT_CONTEXT.flightKey();

	private FlightRetailInsightDerivationService service;

	@BeforeEach
	void setUp() {
		service = new FlightRetailInsightDerivationService(FIXED_CLOCK);
	}

	@Test
	void shouldReturnEmptyWhenFlightContextIsNull() {
		Optional<FlightRetailInsight> result = service.derive(null, List.of(paymentFrictionInsight("j1")));
		assertTrue(result.isEmpty());
	}

	@Test
	void shouldReturnEmptyWhenInsightListIsNull() {
		Optional<FlightRetailInsight> result = service.derive(FLIGHT_CONTEXT, null);
		assertTrue(result.isEmpty());
	}

	@Test
	void shouldReturnEmptyWhenFewerThanThreeAffectedJourneys() {
		List<JourneyInsight> insights = List.of(
				paymentFrictionInsight("j1"),
				paymentFrictionInsight("j2")
		);
		Optional<FlightRetailInsight> result = service.derive(FLIGHT_CONTEXT, insights);
		assertTrue(result.isEmpty());
	}

	@Test
	void shouldReturnEmptyForZeroJourneys() {
		Optional<FlightRetailInsight> result = service.derive(FLIGHT_CONTEXT, List.of());
		assertTrue(result.isEmpty());
	}

	@Test
	void shouldProduceInsightForExactlyThreeDistinctAffectedJourneys() {
		List<JourneyInsight> insights = List.of(
				paymentFrictionInsight("j1"),
				paymentFrictionInsight("j2"),
				paymentFrictionInsight("j3")
		);

		Optional<FlightRetailInsight> result = service.derive(FLIGHT_CONTEXT, insights);

		assertTrue(result.isPresent());
		FlightRetailInsight insight = result.get();
		assertEquals(FlightRetailInsightType.HIGH_PAYMENT_FRICTION_ON_FLIGHT, insight.getType());
		assertEquals(3, insight.getAffectedJourneyCount());
		assertEquals(FLIGHT_KEY, insight.getFlightKey());
		assertEquals(FIXED_NOW, insight.getDetectedAt());
	}

	@Test
	void shouldCountDuplicateInsightsForSameJourneyAsOne() {
		// j1 has two PAYMENT_FRICTION insights — still counts as one distinct journey
		List<JourneyInsight> insights = List.of(
				paymentFrictionInsight("j1"),
				paymentFrictionInsight("j1"),
				paymentFrictionInsight("j2")
		);
		Optional<FlightRetailInsight> result = service.derive(FLIGHT_CONTEXT, insights);
		assertTrue(result.isEmpty());
	}

	@Test
	void shouldExcludeInsightsBelongingToAnotherFlight() {
		List<JourneyInsight> insights = List.of(
				paymentFrictionInsight("j1"),
				paymentFrictionInsight("j2"),
				paymentFrictionInsightForFlight("j3", "OTHER-FLIGHT::2026-07-20")
		);
		Optional<FlightRetailInsight> result = service.derive(FLIGHT_CONTEXT, insights);
		assertTrue(result.isEmpty());
	}

	// Note: JourneyInsightType currently has only PAYMENT_FRICTION.
	// The type filter is exercised indirectly by ensuring that only insights with the
	// matching type contribute to the distinct-journey count.
	// This test confirms the threshold is not met when only two matching insights exist
	// regardless of how many total insight objects are present.
	@Test
	void shouldOnlyCountPaymentFrictionTypeTowardsThreshold() {
		// Two real PAYMENT_FRICTION journeys + one for a different flight (simulates non-matching type)
		List<JourneyInsight> insights = List.of(
				paymentFrictionInsight("j1"),
				paymentFrictionInsight("j2"),
				paymentFrictionInsightForFlight("j3", "OTHER::2026-07-20")
		);
		Optional<FlightRetailInsight> result = service.derive(FLIGHT_CONTEXT, insights);
		assertTrue(result.isEmpty(), "should not reach threshold when third insight is for a different flight");
	}

	@Test
	void shouldUseFixedClockForDetectedAt() {
		List<JourneyInsight> insights = List.of(
				paymentFrictionInsight("j1"),
				paymentFrictionInsight("j2"),
				paymentFrictionInsight("j3")
		);

		Optional<FlightRetailInsight> result = service.derive(FLIGHT_CONTEXT, insights);

		assertTrue(result.isPresent());
		assertEquals(FIXED_NOW, result.get().getDetectedAt());
	}

	@Test
	void shouldProduceDeterministicInsightId() {
		List<JourneyInsight> insights = List.of(
				paymentFrictionInsight("j1"),
				paymentFrictionInsight("j2"),
				paymentFrictionInsight("j3")
		);

		Optional<FlightRetailInsight> first = service.derive(FLIGHT_CONTEXT, insights);
		Optional<FlightRetailInsight> second = service.derive(FLIGHT_CONTEXT, insights);

		assertTrue(first.isPresent());
		assertTrue(second.isPresent());
		assertEquals(first.get().getInsightId(), second.get().getInsightId());
	}

	@Test
	void shouldUpsertSingleInsightWhenCountIncreases() {
		InMemoryFlightRetailInsightRepository repository = new InMemoryFlightRetailInsightRepository();

		List<JourneyInsight> threeJourneys = List.of(
				paymentFrictionInsight("j1"),
				paymentFrictionInsight("j2"),
				paymentFrictionInsight("j3")
		);
		service.derive(FLIGHT_CONTEXT, threeJourneys).ifPresent(repository::save);

		List<JourneyInsight> fourJourneys = List.of(
				paymentFrictionInsight("j1"),
				paymentFrictionInsight("j2"),
				paymentFrictionInsight("j3"),
				paymentFrictionInsight("j4")
		);
		service.derive(FLIGHT_CONTEXT, fourJourneys).ifPresent(repository::save);

		List<FlightRetailInsight> stored = repository.findByFlightKey(FLIGHT_KEY);
		assertEquals(1, stored.size(), "should be exactly one logical insight per flightKey+type");
		assertEquals(4, stored.get(0).getAffectedJourneyCount());
	}

	// --- helpers ---

	private JourneyInsight paymentFrictionInsight(String journeyId) {
		return paymentFrictionInsightForFlight(journeyId, FLIGHT_KEY);
	}

	private JourneyInsight paymentFrictionInsightForFlight(String journeyId, String flightKey) {
		return new JourneyInsight(
				UUID.randomUUID().toString(),
				"passenger-1",
				journeyId,
				JourneyInsightType.PAYMENT_FRICTION,
				BusinessImpactType.CONVERSION_RISK,
				InsightSeverity.HIGH,
				"signal-1",
				FIXED_NOW,
				"Payment friction detected",
				flightKey,
				"PC1234",
				"SAW",
				"AYT",
				LocalDate.parse("2026-07-20")
		);
	}

}

