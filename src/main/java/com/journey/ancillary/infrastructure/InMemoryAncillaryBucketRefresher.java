package com.journey.ancillary.infrastructure;

import java.time.Clock;

import com.journey.ancillary.domain.AncillaryBucketRefresher;
import com.journey.ancillary.domain.RefreshResult;

/**
 * There is nothing to refresh in the in-memory profile: buckets are computed per request, so they
 * are never stale. The call still reports the row count it would have produced, which keeps
 * {@code POST /ancillary/refresh} a meaningful smoke test in both profiles rather than a 404 in one.
 */
public class InMemoryAncillaryBucketRefresher implements AncillaryBucketRefresher {

	private final InMemoryAncillaryBucketRepository repository;
	private final Clock clock;

	public InMemoryAncillaryBucketRefresher(InMemoryAncillaryBucketRepository repository, Clock clock) {
		this.repository = repository;
		this.clock = clock;
	}

	@Override
	public RefreshResult refresh() {
		return new RefreshResult(clock.instant(), repository.calculateAll().size(), 0L);
	}
}
