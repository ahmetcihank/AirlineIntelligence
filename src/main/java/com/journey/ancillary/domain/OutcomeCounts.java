package com.journey.ancillary.domain;

import java.util.EnumMap;
import java.util.Map;

/**
 * The seven outcome counters of one bucket cell, kept together so that the invariant they share
 * travels with them.
 *
 * <p>Invariant: the seven always sum to the cell's booking count, because every booked journey is
 * classified exactly once per product type. A cell where they do not is a classification bug, and
 * {@code BucketOutcomeSumTest} asserts it per row.
 */
public record OutcomeCounts(
		long bought,
		long includedInFare,
		long removedAfterPayFail,
		long addedRemoved,
		long shownNotAdded,
		long notShown,
		long untracked) {

	public static final OutcomeCounts EMPTY = new OutcomeCounts(0, 0, 0, 0, 0, 0, 0);

	public static OutcomeCounts of(Map<AncillaryOutcome, Long> counts) {
		Map<AncillaryOutcome, Long> source = counts == null ? Map.of() : counts;
		return new OutcomeCounts(
				source.getOrDefault(AncillaryOutcome.BOUGHT, 0L),
				source.getOrDefault(AncillaryOutcome.INCLUDED_IN_FARE, 0L),
				source.getOrDefault(AncillaryOutcome.REMOVED_AFTER_PAY_FAIL, 0L),
				source.getOrDefault(AncillaryOutcome.ADDED_REMOVED, 0L),
				source.getOrDefault(AncillaryOutcome.SHOWN_NOT_ADDED, 0L),
				source.getOrDefault(AncillaryOutcome.NOT_SHOWN, 0L),
				source.getOrDefault(AncillaryOutcome.UNTRACKED, 0L));
	}

	public long get(AncillaryOutcome outcome) {
		return switch (outcome) {
			case BOUGHT -> bought;
			case INCLUDED_IN_FARE -> includedInFare;
			case REMOVED_AFTER_PAY_FAIL -> removedAfterPayFail;
			case ADDED_REMOVED -> addedRemoved;
			case SHOWN_NOT_ADDED -> shownNotAdded;
			case NOT_SHOWN -> notShown;
			case UNTRACKED -> untracked;
		};
	}

	public long total() {
		return bought + includedInFare + removedAfterPayFail + addedRemoved + shownNotAdded
				+ notShown + untracked;
	}

	/** Bookings that could have bought this product: everything but the ineligible outcomes. */
	public long eligible() {
		return total() - includedInFare - untracked;
	}

	/** Eligible bookings that did not buy — the population a leakage breakdown divides up. */
	public long eligibleNonBuyers() {
		return eligible() - bought;
	}

	public OutcomeCounts plus(OutcomeCounts other) {
		return new OutcomeCounts(
				bought + other.bought,
				includedInFare + other.includedInFare,
				removedAfterPayFail + other.removedAfterPayFail,
				addedRemoved + other.addedRemoved,
				shownNotAdded + other.shownNotAdded,
				notShown + other.notShown,
				untracked + other.untracked);
	}

	public Map<AncillaryOutcome, Long> asMap() {
		Map<AncillaryOutcome, Long> map = new EnumMap<>(AncillaryOutcome.class);
		for (AncillaryOutcome outcome : AncillaryOutcome.values()) {
			map.put(outcome, get(outcome));
		}
		return map;
	}
}
