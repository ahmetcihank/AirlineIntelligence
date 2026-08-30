package com.journey.airlinejourney.infrastructure.api.journey;

import java.time.Instant;

import com.journey.airlinejourney.domain.action.SuggestedAction;
import com.journey.airlinejourney.domain.action.SuggestedActionType;

/**
 * A persisted suggested action. {@code passengerId} / {@code journeyId} are omitted — they are
 * identical to the enclosing {@link JourneyDetailResponse}.
 */
public record SuggestedActionResponse(
		String actionId,
		SuggestedActionType actionType,
		String sourceInsightId,
		Instant suggestedAt,
		String reason
) {

	public static SuggestedActionResponse from(SuggestedAction action) {
		return new SuggestedActionResponse(
				action.actionId(),
				action.actionType(),
				action.sourceInsightId(),
				action.suggestedAt(),
				action.reason()
		);
	}
}
