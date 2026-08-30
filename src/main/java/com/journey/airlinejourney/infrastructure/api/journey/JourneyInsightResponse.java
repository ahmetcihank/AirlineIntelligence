package com.journey.airlinejourney.infrastructure.api.journey;

import java.time.Instant;
import java.time.LocalDate;

import com.journey.airlinejourney.domain.insight.BusinessImpactType;
import com.journey.airlinejourney.domain.insight.InsightSeverity;
import com.journey.airlinejourney.domain.insight.JourneyInsight;
import com.journey.airlinejourney.domain.insight.JourneyInsightType;

/**
 * A persisted insight. {@code passengerId} / {@code journeyId} are omitted — they are identical to
 * the enclosing {@link JourneyDetailResponse}.
 */
public record JourneyInsightResponse(
		String insightId,
		JourneyInsightType type,
		BusinessImpactType businessImpact,
		InsightSeverity severity,
		String sourceSignalId,
		Instant detectedAt,
		String explanation,
		String flightKey,
		String flightNumber,
		String origin,
		String destination,
		LocalDate departureDate
) {

	public static JourneyInsightResponse from(JourneyInsight insight) {
		return new JourneyInsightResponse(
				insight.insightId(),
				insight.type(),
				insight.businessImpact(),
				insight.severity(),
				insight.sourceSignalId(),
				insight.detectedAt(),
				insight.explanation(),
				insight.flightKey(),
				insight.flightNumber(),
				insight.origin(),
				insight.destination(),
				insight.departureDate()
		);
	}
}
