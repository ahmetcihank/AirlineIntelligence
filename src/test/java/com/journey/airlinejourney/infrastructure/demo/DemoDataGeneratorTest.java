package com.journey.airlinejourney.infrastructure.demo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import com.journey.airlinejourney.domain.journeyevent.FlightContext;
import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventType;

import org.junit.jupiter.api.Test;

/**
 * Pure generation tests: no Spring context, no pipeline. They assert against the observable output
 * of {@link DemoDataGenerator#buildJourneys(DemoScenario)} rather than any private helper.
 */
class DemoDataGeneratorTest {

	private static final FlightContext FLIGHT =
			new FlightContext("TK9999", "IST", "AMS", LocalDate.of(2026, 8, 15));
	private static final AncillaryProfile PROFILE = AncillaryProfile.risingTowardsDeparture(
			new BigDecimal("45.00"), 0.20, 0.25, 0.32, 0.38, 0.45, 0.50, 0.55);

	private DemoDataGenerator generatorWithSeed(long seed) {
		DemoProperties properties = new DemoProperties();
		properties.setSeed(seed);
		// The processing service is never touched by buildJourneys, so a null is safe here.
		return new DemoDataGenerator(null, properties);
	}

	@Test
	void generatesOneJourneyPerConfiguredCount() {
		DemoScenario scenario = new DemoScenario("Mixed", FLIGHT, PROFILE, 10, 5, 3, 2);

		List<DemoJourney> journeys = generatorWithSeed(42).buildJourneys(scenario);

		assertEquals(20, journeys.size());
		assertEquals(10, count(journeys, JourneyTemplate.SUCCESSFUL));
		assertEquals(5, count(journeys, JourneyTemplate.PAYMENT_FRICTION));
		assertEquals(3, count(journeys, JourneyTemplate.BAGGAGE_ABANDONMENT));
		assertEquals(2, count(journeys, JourneyTemplate.SEAT_ABANDONMENT));
	}

	@Test
	void producesEquivalentOutputForSameScenarioAndSeed() {
		DemoScenario scenario = new DemoScenario("Mixed", FLIGHT, PROFILE, 10, 5, 3, 2);

		List<DemoJourney> first = generatorWithSeed(42).buildJourneys(scenario);
		List<DemoJourney> second = generatorWithSeed(42).buildJourneys(scenario);

		// Records compare deeply, so this asserts identical templates, ids, ordering, contexts and timestamps.
		assertEquals(first, second);
	}

	@Test
	void paymentFrictionJourneyFollowsTheProductionEventSequence() {
		DemoScenario scenario = new DemoScenario("Friction", FLIGHT, PROFILE, 0, 1, 0, 0);

		DemoJourney journey = generatorWithSeed(42).buildJourneys(scenario).get(0);

		assertEquals(JourneyTemplate.PAYMENT_FRICTION, journey.template());
		assertEquals(List.of(
						JourneyEventType.FLIGHT_SEARCHED,
						JourneyEventType.OFFER_VIEWED,
						JourneyEventType.PRODUCT_ADDED_TO_BASKET,
						JourneyEventType.PAYMENT_FAILED,
						JourneyEventType.PAYMENT_FAILED,
						JourneyEventType.CHECKOUT_ABANDONED),
				journey.events().stream().map(JourneyEvent::getType).toList());

		// Events within a journey are chronologically ordered.
		List<Instant> times = journey.events().stream().map(JourneyEvent::getOccurredAt).toList();
		for (int i = 1; i < times.size(); i++) {
			assertTrue(!times.get(i).isBefore(times.get(i - 1)), "events must be chronologically ordered");
		}
	}

	private long count(List<DemoJourney> journeys, JourneyTemplate template) {
		return journeys.stream().filter(j -> j.template() == template).count();
	}
}
