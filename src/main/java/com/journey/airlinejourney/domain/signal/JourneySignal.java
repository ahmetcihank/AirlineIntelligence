package com.journey.airlinejourney.domain.signal;

import java.time.Instant;

import com.journey.airlinejourney.domain.journeyevent.JourneyEventType;

public record JourneySignal(
		String signalId,
		String passengerId,
		String journeyId,
		JourneySignalType signalType,
		JourneyEventType sourceEventType,
		Instant detectedAt,
		double confidence,
		String reason
) {

	public JourneySignal {
		if (signalId == null || signalId.isBlank()) {
			throw new IllegalArgumentException("signalId cannot be null or blank");
		}
		if (passengerId == null || passengerId.isBlank()) {
			throw new IllegalArgumentException("passengerId cannot be null or blank");
		}
		if (journeyId == null || journeyId.isBlank()) {
			throw new IllegalArgumentException("journeyId cannot be null or blank");
		}
		if (signalType == null) {
			throw new IllegalArgumentException("signalType cannot be null");
		}
		if (sourceEventType == null) {
			throw new IllegalArgumentException("sourceEventType cannot be null");
		}
		if (detectedAt == null) {
			throw new IllegalArgumentException("detectedAt cannot be null");
		}
		if (confidence < 0.0 || confidence > 1.0) {
			throw new IllegalArgumentException("confidence must be between 0.0 and 1.0");
		}
		if (reason == null || reason.isBlank()) {
			throw new IllegalArgumentException("reason cannot be null or blank");
		}
	}
}
