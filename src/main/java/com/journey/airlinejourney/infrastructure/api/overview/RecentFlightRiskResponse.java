package com.journey.airlinejourney.infrastructure.api.overview;

import java.time.Instant;

import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsight;
import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsightType;

/**
 * Recent flight-level risk preview. Reads the persisted {@link FlightRetailInsight} projection
 * directly; {@code type} is the flight-level insight type as stored (no journey-level business
 * impact is mapped in here).
 */
public record RecentFlightRiskResponse(
		String flightKey,
		FlightRetailInsightType type,
		int affectedJourneyCount,
		Instant detectedAt
) {

	public static RecentFlightRiskResponse from(FlightRetailInsight insight) {
		return new RecentFlightRiskResponse(
				insight.getFlightKey(),
				insight.getType(),
				insight.getAffectedJourneyCount(),
				insight.getDetectedAt()
		);
	}
}
