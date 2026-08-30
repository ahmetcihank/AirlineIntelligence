package com.journey.airlinejourney.infrastructure.api.journey;

import java.time.Instant;

import com.journey.airlinejourney.domain.journeyevent.JourneyEventType;
import com.journey.airlinejourney.domain.signal.JourneySignal;
import com.journey.airlinejourney.domain.signal.JourneySignalType;

/**
 * A persisted signal. {@code passengerId} / {@code journeyId} are omitted — they are identical to
 * the enclosing {@link JourneyDetailResponse}.
 */
public record JourneySignalResponse(
		String signalId,
		JourneySignalType signalType,
		JourneyEventType sourceEventType,
		Instant detectedAt,
		double confidence,
		String reason
) {

	public static JourneySignalResponse from(JourneySignal signal) {
		return new JourneySignalResponse(
				signal.signalId(),
				signal.signalType(),
				signal.sourceEventType(),
				signal.detectedAt(),
				signal.confidence(),
				signal.reason()
		);
	}
}
