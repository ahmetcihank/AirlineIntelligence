package com.journey.ancillary.domain;

/**
 * Write port for rebuilding the bucket. The event history stays the source of truth, so a refresh
 * is always a full recomputation: there is no incremental counter to drift.
 */
public interface AncillaryBucketRefresher {

	RefreshResult refresh();
}
