package com.journey.airlinejourney.infrastructure.api.flightinsight;

import java.time.Instant;

import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsight;
import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsightType;

public record FlightRetailInsightItemResponse(
		String insightId,
		FlightRetailInsightType type,
		int affectedJourneyCount,
		String explanation,
		Instant detectedAt
) {

	public static FlightRetailInsightItemResponse from(FlightRetailInsight insight) {
		return new FlightRetailInsightItemResponse(
				insight.getInsightId(),
				insight.getType(),
				insight.getAffectedJourneyCount(),
				insight.getExplanation(),
				insight.getDetectedAt()
		);
	}
}
