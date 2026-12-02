package com.journey.ancillary.api;

import com.journey.ancillary.domain.AncillaryActionPolicy;

/**
 * What to do about it, in words someone can act on. Always a suggestion for a person: nothing here
 * changes a price or a placement by itself.
 */
public record SuggestedActionResponse(String type, String reason) {

	public static SuggestedActionResponse from(AncillaryActionPolicy.Recommendation recommendation) {
		return new SuggestedActionResponse(recommendation.actionType().name(), recommendation.reason());
	}
}
