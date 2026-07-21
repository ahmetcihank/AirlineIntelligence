package com.journey.airlinejourney.domain.journey;

import java.util.List;

import com.journey.airlinejourney.domain.insight.JourneyInsight;
import com.journey.airlinejourney.domain.journeyevent.FlightContext;

public record JourneyInsightsGeneratedEvent(
		String journeyId,
		FlightContext flightContext,
		List<JourneyInsight> newInsights
) {
	public JourneyInsightsGeneratedEvent {
		newInsights = newInsights == null ? List.of() : List.copyOf(newInsights);
	}
}
