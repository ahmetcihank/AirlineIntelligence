package com.journey.airlinejourney.domain.action;

import java.time.Instant;

public record SuggestedAction(
		String actionId,
		String passengerId,
		String journeyId,
		SuggestedActionType actionType,
		String sourceInsightId,
		Instant suggestedAt,
		String reason
) {

	public SuggestedAction {
		if (actionId == null || actionId.isBlank()) {
			throw new IllegalArgumentException("actionId cannot be null or blank");
		}
		if (passengerId == null || passengerId.isBlank()) {
			throw new IllegalArgumentException("passengerId cannot be null or blank");
		}
		if (journeyId == null || journeyId.isBlank()) {
			throw new IllegalArgumentException("journeyId cannot be null or blank");
		}
		if (actionType == null) {
			throw new IllegalArgumentException("actionType cannot be null");
		}
		if (sourceInsightId == null || sourceInsightId.isBlank()) {
			throw new IllegalArgumentException("sourceInsightId cannot be null or blank");
		}
		if (suggestedAt == null) {
			throw new IllegalArgumentException("suggestedAt cannot be null");
		}
		if (reason == null || reason.isBlank()) {
			throw new IllegalArgumentException("reason cannot be null or blank");
		}
	}
}
