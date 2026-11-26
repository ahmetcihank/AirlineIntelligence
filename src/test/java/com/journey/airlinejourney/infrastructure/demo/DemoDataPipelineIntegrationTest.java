package com.journey.airlinejourney.infrastructure.demo;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsight;
import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsightRepository;
import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsightType;
import com.journey.airlinejourney.domain.insight.JourneyInsight;
import com.journey.airlinejourney.domain.insight.JourneyInsightRepository;
import com.journey.airlinejourney.domain.insight.JourneyInsightType;
import com.journey.airlinejourney.domain.journeyevent.FlightContext;
import com.journey.demo.DemoApplication;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * Proves that demo data passes through the real pipeline: the generator feeds events into
 * {@link com.journey.airlinejourney.application.JourneyEventProcessingService} and the production
 * derivation logic (not the test) produces the resulting journey insights and the flight-level
 * insight.
 *
 * <p>Runs under the {@code demo} profile (which layers on the in-memory store) with auto-seeding
 * disabled so the startup initializer does not run; the scenario is driven explicitly. The
 * flight-retail-insight listener is {@code @Async @TransactionalEventListener(AFTER_COMMIT)}, so we
 * poll with Awaitility rather than asserting synchronously.
 */
@SpringBootTest(classes = DemoApplication.class, properties = "demo.seed-data=false")
@ActiveProfiles("demo")
class DemoDataPipelineIntegrationTest {

	@Autowired
	private DemoDataGenerator generator;
	@Autowired
	private JourneyInsightRepository journeyInsightRepository;
	@Autowired
	private FlightRetailInsightRepository flightRetailInsightRepository;

	@Test
	void seededPaymentCrisisIsInterpretedByTheRealEngine() {
		FlightContext flight = new FlightContext("TK-PIPE", "IST", "FRA", LocalDate.of(2026, 8, 15));
		String flightKey = flight.flightKey();
		DemoScenario scenario = new DemoScenario("Pipeline Payment Crisis", flight,
				AncillaryProfile.risingTowardsDeparture(new BigDecimal("45.00"),
						0.20, 0.25, 0.32, 0.38, 0.45, 0.50, 0.55),
				2, 3, 0, 0);

		int generated = generator.generate(scenario);
		assertEquals(5, generated);

		// The engine — not the test — derived the PAYMENT_FRICTION journey insights (one per
		// PAYMENT_FAILED event, so two per friction journey), spanning three distinct journeys.
		List<JourneyInsight> journeyInsights = journeyInsightRepository.findByFlightKey(flightKey);
		assertTrue(journeyInsights.stream().allMatch(i -> i.type() == JourneyInsightType.PAYMENT_FRICTION));
		assertEquals(3, journeyInsights.stream().map(JourneyInsight::journeyId).distinct().count());

		// The async AFTER_COMMIT aggregator derives the flight-level insight once the threshold is met.
		await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
			List<FlightRetailInsight> insights = flightRetailInsightRepository.findByFlightKey(flightKey);
			assertEquals(1, insights.size());
			assertEquals(FlightRetailInsightType.HIGH_PAYMENT_FRICTION_ON_FLIGHT, insights.get(0).getType());
			assertEquals(3, insights.get(0).getAffectedJourneyCount());
		});
	}
}
