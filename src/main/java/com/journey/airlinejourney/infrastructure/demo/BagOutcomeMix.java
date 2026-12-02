package com.journey.airlinejourney.infrastructure.demo;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * How the bookings in one DTD band divide up: who buys the bag, and what the rest did instead.
 *
 * <p>Shares are absolute over all eligible bookings in the band and must sum to one. Describing a
 * flight this way rather than by an attach rate alone is what lets the demo dataset carry three
 * different <em>reasons</em> for an identical-looking shortfall, which is the whole point of the
 * outcome layer.
 *
 * <p>Fares that already include the bag and bookings older than offer tracking are not in here:
 * those are decided by the fare family and by the date, not by the passenger.
 */
public record BagOutcomeMix(
		double bought,
		double addedRemoved,
		double removedAfterPayFail,
		double shownNotAdded,
		double notShown) {

	private static final double TOLERANCE = 0.0001;

	public BagOutcomeMix {
		double total = bought + addedRemoved + removedAfterPayFail + shownNotAdded + notShown;
		if (Math.abs(total - 1.0) > TOLERANCE) {
			throw new IllegalArgumentException("Outcome shares must sum to 1, were " + total);
		}
	}

	/** In fill order, so quota assignment is deterministic. */
	public Map<DemoBagOutcome, Double> shares() {
		Map<DemoBagOutcome, Double> shares = new LinkedHashMap<>();
		shares.put(DemoBagOutcome.BOUGHT, bought);
		shares.put(DemoBagOutcome.ADDED_REMOVED, addedRemoved);
		shares.put(DemoBagOutcome.REMOVED_AFTER_PAY_FAIL, removedAfterPayFail);
		shares.put(DemoBagOutcome.SHOWN_NOT_ADDED, shownNotAdded);
		shares.put(DemoBagOutcome.NOT_SHOWN, notShown);
		return shares;
	}
}
