package com.journey.airlinejourney.domain.insight;

import java.time.Instant;
import java.time.LocalDate;

public record JourneyInsight(
		String insightId,
		String passengerId,
		String journeyId,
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

	public JourneyInsight(String insightId, String passengerId, String journeyId,
			JourneyInsightType type, BusinessImpactType businessImpact, InsightSeverity severity,
			String sourceSignalId, Instant detectedAt, String explanation) {
		this(insightId, passengerId, journeyId, type, businessImpact, severity, sourceSignalId, detectedAt,
				explanation, null, null, null, null, null);
	}

	public JourneyInsight {
		if (insightId == null || insightId.isBlank()) {
			throw new IllegalArgumentException("insightId cannot be null or blank");
		}
		if (passengerId == null || passengerId.isBlank()) {
			throw new IllegalArgumentException("passengerId cannot be null or blank");
		}
		if (journeyId == null || journeyId.isBlank()) {
			throw new IllegalArgumentException("journeyId cannot be null or blank");
		}
		if (type == null) {
			throw new IllegalArgumentException("type cannot be null");
		}
		if (businessImpact == null) {
			throw new IllegalArgumentException("businessImpact cannot be null");
		}
		if (severity == null) {
			throw new IllegalArgumentException("severity cannot be null");
		}
		if (sourceSignalId == null || sourceSignalId.isBlank()) {
			throw new IllegalArgumentException("sourceSignalId cannot be null or blank");
		}
		if (detectedAt == null) {
			throw new IllegalArgumentException("detectedAt cannot be null");
		}
		if (explanation == null || explanation.isBlank()) {
			throw new IllegalArgumentException("explanation cannot be null or blank");
		}
	}
}
