package com.journey.airlinejourney.domain.journeyevent;

import java.time.Instant;
import java.util.UUID;

final class JourneyEventIdentity {

	private JourneyEventIdentity() {
	}

	static String newEventId() {
		return "evt_" + UUID.randomUUID();
	}

	static void validate(String eventId, int eventVersion, String passengerId, String journeyId, Instant occurredAt) {
		if (eventId == null || eventId.isBlank()) {
			throw new IllegalArgumentException("eventId cannot be null or blank");
		}
		if (eventVersion < 1) {
			throw new IllegalArgumentException("eventVersion must be at least 1");
		}
		if (passengerId == null || passengerId.isBlank()) {
			throw new IllegalArgumentException("passengerId cannot be null or blank");
		}
		if (journeyId == null || journeyId.isBlank()) {
			throw new IllegalArgumentException("journeyId cannot be null or blank");
		}
		if (occurredAt == null) {
			throw new IllegalArgumentException("occurredAt cannot be null");
		}
	}
}
