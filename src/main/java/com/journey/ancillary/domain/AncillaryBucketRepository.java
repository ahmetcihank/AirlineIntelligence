package com.journey.ancillary.domain;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Read port over the ancillary bucket. Implementations differ in where the buckets come from —
 * a materialized view on PostgreSQL, a recomputation from event history in memory — but both
 * return the same rows for the same events.
 */
public interface AncillaryBucketRepository {

	/** Buckets matching the query's filters and date window, at the view's native grain. */
	List<AncillaryBucket> find(AttachRateQuery query);

	/** When the buckets were last rebuilt, or empty if they never have been. */
	Optional<Instant> lastRefreshedAt();
}
