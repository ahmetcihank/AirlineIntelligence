package com.journey.ancillary.application;

import com.journey.ancillary.domain.AncillaryBucketRefresher;
import com.journey.ancillary.domain.RefreshResult;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * One refresh of everything derived: the buckets, then the findings drawn from them.
 *
 * <p>They belong in one call because a finding is only ever a statement about the current buckets.
 * Rebuilding the numbers without rebuilding the findings would leave the overview recommending an
 * action for a leak that has already been fixed, which is worse than showing nothing.
 *
 * <p>Deriving findings must not take the refresh down with it: fresh numbers and stale findings is
 * a far better state than no fresh numbers at all.
 */
@Service
public class AncillaryRefreshService {

	private static final Logger log = LoggerFactory.getLogger(AncillaryRefreshService.class);

	private final AncillaryBucketRefresher refresher;
	private final RouteAncillaryInsightDerivationService insightDerivationService;

	public AncillaryRefreshService(AncillaryBucketRefresher refresher,
			RouteAncillaryInsightDerivationService insightDerivationService) {
		this.refresher = refresher;
		this.insightDerivationService = insightDerivationService;
	}

	public RefreshResult refresh() {
		RefreshResult result = refresher.refresh();
		try {
			insightDerivationService.deriveAll();
		}
		catch (RuntimeException ex) {
			log.error("Bucket refresh succeeded but insight derivation failed; "
					+ "findings are now older than the numbers they describe", ex);
		}
		return result;
	}
}
