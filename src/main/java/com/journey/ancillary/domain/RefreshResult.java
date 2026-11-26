package com.journey.ancillary.domain;

import java.time.Instant;

/** Outcome of one bucket rebuild. */
public record RefreshResult(Instant refreshedAt, long rowCount, long durationMs) {
}
