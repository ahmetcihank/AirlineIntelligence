package com.journey.airlinejourney.infrastructure.api.overview;

import java.time.Instant;

import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventType;

public record RecentJourneyActivityResponse(
		String journeyId,
		String passengerId,
		JourneyEventType eventType,
		Instant occurredAt
) {

	public static RecentJourneyActivityResponse from(JourneyEvent event) {
		return new RecentJourneyActivityResponse(
				event.getJourneyId(),
				event.getPassengerId(),
				event.getType(),
				event.getOccurredAt()
		);
	}
}
