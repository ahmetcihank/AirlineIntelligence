package com.journey.ancillary.infrastructure;

import java.time.Instant;

/**
 * Published after every bucket refresh, scheduled or manual.
 *
 * <p>It exists so refresh behaviour is observable without reading logs: a refresh that stops
 * firing, or one whose {@code durationMs} creeps towards its hourly slot, is the earliest warning
 * that the view needs pre-aggregating.
 *
 * @param skipped true when another instance held the refresh lock and this run did no work; the
 *                remaining fields then describe the state that run left behind, not this one
 */
public record AncillaryBucketRefreshed(Instant refreshedAt, long rowCount, long durationMs, boolean skipped) {
}
