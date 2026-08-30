package com.journey.airlinejourney.infrastructure.api.journey;

import java.time.Instant;

import com.journey.airlinejourney.application.JourneySummary;
import com.journey.airlinejourney.domain.journey.JourneyStage;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventType;

/**
 * One row of {@code GET /journeys}. {@code lastEventType} and {@code flightKey} may be {@code null}.
 */
public record JourneySummaryResponse(
		String journeyId,
		String passengerId,
		JourneyStage journeyStage,
		JourneyEventType lastEventType,
		String flightKey,
		Instant lastUpdatedAt
) {

	public static JourneySummaryResponse from(JourneySummary summary) {
		return new JourneySummaryResponse(
				summary.journeyId(),
				summary.passengerId(),
				summary.journeyStage(),
				summary.lastEventType(),
				summary.flightKey(),
				summary.lastUpdatedAt()
		);
	}
}
