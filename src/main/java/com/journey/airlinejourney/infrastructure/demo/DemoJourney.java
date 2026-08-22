package com.journey.airlinejourney.infrastructure.demo;

import java.util.List;

import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;

/**
 * A single generated passenger journey: its stable identifiers, the template it was built from and
 * the ordered raw {@link JourneyEvent}s that will be fed into the processing pipeline. Returned by
 * {@link DemoDataGenerator#buildJourneys(DemoScenario)} so callers (and tests) can observe the
 * generated facts without triggering any side effects.
 */
public record DemoJourney(
		String journeyId,
		String passengerId,
		JourneyTemplate template,
		List<JourneyEvent> events) {
}
