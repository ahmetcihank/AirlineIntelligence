package com.journey.airlinejourney.acceptance;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.journey.airlinejourney.application.JourneyEventProcessingService;
import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsight;
import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsightRepository;
import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsightType;
import com.journey.airlinejourney.domain.insight.JourneyInsight;
import com.journey.airlinejourney.domain.insight.JourneyInsightRepository;
import com.journey.airlinejourney.domain.insight.JourneyInsightType;
import com.journey.airlinejourney.domain.journeyevent.ChannelContext;
import com.journey.airlinejourney.domain.journeyevent.FlightContext;
import com.journey.airlinejourney.domain.journeyevent.PaymentFailed;
import com.journey.airlinejourney.domain.journeyevent.SalesChannel;
import com.journey.airlinejourney.infrastructure.persistence.jpa.AbstractPostgresIntegrationTest;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * End-to-end acceptance test for the Journey Engine flight-retail-insight flow.
 *
 * <p>It drives the real Spring context on a Testcontainers PostgreSQL database (Flyway builds the
 * schema, {@code ddl-auto=validate} verifies the JPA mappings) and exercises the full business flow
 * through the normal use-case entry point {@link JourneyEventProcessingService#process}:
 *
 * <pre>
 * three passenger journeys on the same flight
 *   → each produces a PAYMENT_FRICTION journey insight
 *   → JourneyInsightsGeneratedEvent is published
 *   → the journey transaction commits
 *   → the async AFTER_COMMIT listener runs
 *   → HIGH_PAYMENT_FRICTION_ON_FLIGHT is derived and persisted
 * </pre>
 *
 * <p>The test is deliberately <strong>not</strong> {@code @Transactional}: the production listener
 * is an {@code @Async @TransactionalEventListener(AFTER_COMMIT)}, so the journey-processing
 * transaction must commit for real for the listener to fire. It reuses the shared container from
 * {@link AbstractPostgresIntegrationTest} and pins {@code @ActiveProfiles("postgres")} so the JPA
 * persistence wiring (rather than the default in-memory profile) is active.
 */
@ActiveProfiles("postgres")
class FlightRetailInsightAcceptanceTest extends AbstractPostgresIntegrationTest {

	@Autowired
	private JourneyEventProcessingService processingService;
	@Autowired
	private JourneyInsightRepository journeyInsightRepository;
	@Autowired
	private FlightRetailInsightRepository flightRetailInsightRepository;
	@Autowired
	private JdbcTemplate jdbcTemplate;

	// A unique flight per run keeps the flightKey collision-free even before cleanup runs.
	private final String runToken = UUID.randomUUID().toString().substring(0, 8);
	private final FlightContext flight = new FlightContext(
			"PC-ACC-" + runToken, "IST", "LHR", LocalDate.of(2026, 8, 15));

	@BeforeEach
	void cleanDatabase() {
		// The Spring context and container are shared across integration tests, and the acceptance
		// flow commits for real (no rollback cleanup), so wipe the tables explicitly before each run.
		jdbcTemplate.execute("TRUNCATE TABLE journey, journey_event_history, journey_signal, "
				+ "journey_insight, suggested_action, flight_retail_insight, processed_journey_event");
	}

	@Test
	void derivesAndUpsertsFlightRetailInsightAcrossCommittedJourneys() {
		String flightKey = flight.flightKey();

		// --- Journey 1: below threshold, no flight-level insight yet ---
		processJourneyWithPaymentFriction(1);
		assertTrue(flightRetailInsightRepository.findByFlightKey(flightKey).isEmpty(),
				"no flight-level insight should exist after the first journey");

		// --- Journey 2: still below threshold ---
		processJourneyWithPaymentFriction(2);
		assertTrue(flightRetailInsightRepository.findByFlightKey(flightKey).isEmpty(),
				"no flight-level insight should exist after the second journey");

		// --- Journey 3: threshold (3 distinct journeys) reached; async listener derives the insight ---
		processJourneyWithPaymentFriction(3);

		await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
			List<FlightRetailInsight> insights = flightRetailInsightRepository.findByFlightKey(flightKey);
			assertEquals(1, insights.size(), "exactly one logical flight insight expected");
			assertEquals(FlightRetailInsightType.HIGH_PAYMENT_FRICTION_ON_FLIGHT, insights.get(0).getType());
			assertEquals(3, insights.get(0).getAffectedJourneyCount());
		});

		FlightRetailInsight insight = flightRetailInsightRepository.findByFlightKey(flightKey).get(0);
		assertEquals(flightKey, insight.getFlightKey());
		assertEquals(flight.flightNumber(), insight.getFlightNumber());
		assertEquals(flight.origin(), insight.getOrigin());
		assertEquals(flight.destination(), insight.getDestination());
		assertEquals(flight.departureDate(), insight.getDepartureDate());

		// The underlying journey insights were persisted through the real engine, not inserted directly.
		List<JourneyInsight> journeyInsights = journeyInsightRepository.findByFlightKey(flightKey);
		assertEquals(3, journeyInsights.size(), "one PAYMENT_FRICTION journey insight per journey");
		assertTrue(journeyInsights.stream().allMatch(i -> i.type() == JourneyInsightType.PAYMENT_FRICTION));
		assertEquals(3, journeyInsights.stream().map(JourneyInsight::journeyId).distinct().count());

		String firstInsightId = insight.getInsightId();

		// --- Duplicate/upsert check: a 4th qualifying journey updates the same logical insight ---
		processJourneyWithPaymentFriction(4);

		await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
			List<FlightRetailInsight> insights = flightRetailInsightRepository.findByFlightKey(flightKey);
			assertEquals(1, insights.size(), "no duplicate logical flight insight should be created");
			assertEquals(4, insights.get(0).getAffectedJourneyCount());
		});

		FlightRetailInsight updated = flightRetailInsightRepository.findByFlightKey(flightKey).get(0);
		assertEquals(firstInsightId, updated.getInsightId(),
				"upsert must reuse the deterministic insight id, not create a new row");
	}

	/**
	 * Drives one unique passenger journey through the normal use-case entry point with the minimum
	 * event required by the current domain rules to emit a {@link JourneyInsightType#PAYMENT_FRICTION}
	 * insight: a single {@code PaymentFailed} event carrying the shared flight context.
	 */
	private void processJourneyWithPaymentFriction(int index) {
		PaymentFailed event = new PaymentFailed(
				"J-ACC-" + runToken + "-" + index,
				"P-ACC-" + runToken + "-" + index,
				"CARD_DECLINED",
				flight,
				new ChannelContext(SalesChannel.WEB),
				Instant.parse("2026-07-20T10:00:0" + index + "Z"),
				"EVT-ACC-" + runToken + "-" + index,
				1);
		processingService.process(event);
	}
}
