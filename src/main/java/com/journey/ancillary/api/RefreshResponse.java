package com.journey.ancillary.api;

import java.time.Instant;

import com.journey.ancillary.domain.RefreshResult;

public record RefreshResponse(Instant refreshedAt, long rowCount, long durationMs) {

	public static RefreshResponse from(RefreshResult result) {
		return new RefreshResponse(result.refreshedAt(), result.rowCount(), result.durationMs());
	}
}
