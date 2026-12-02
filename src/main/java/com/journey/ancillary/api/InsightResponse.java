package com.journey.ancillary.api;

import com.journey.ancillary.domain.AncillaryActionPolicy;
import com.journey.ancillary.domain.InsightConfidence;

/** What a leaking cell is diagnosed as, and how much weight the diagnosis can carry. */
public record InsightResponse(String type, String confidence) {

	public static InsightResponse from(AncillaryActionPolicy.Recommendation recommendation,
			InsightConfidence confidence) {
		return new InsightResponse(recommendation.insightType().name(), confidence.name());
	}
}
