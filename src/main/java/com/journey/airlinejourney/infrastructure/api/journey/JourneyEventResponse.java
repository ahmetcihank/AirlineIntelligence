package com.journey.airlinejourney.infrastructure.api.journey;

import java.time.Instant;

import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventType;

public record JourneyEventResponse(
		String eventId,
		JourneyEventType eventType,
		Instant occurredAt
) {

	public static JourneyEventResponse from(JourneyEvent event) {
		return new JourneyEventResponse(event.getEventId(), event.getType(), event.getOccurredAt());
	}
}
