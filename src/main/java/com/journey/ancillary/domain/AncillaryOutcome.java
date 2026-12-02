package com.journey.ancillary.domain;

/**
 * Why a booking did or did not end up with a given ancillary.
 *
 * <p>Every booked journey gets exactly one of these per product type. The declaration order is the
 * classification order: the first label that fits wins. That ordering is the definition, not an
 * implementation detail — a passenger whose fare included a bag and who bought another one anyway
 * is a buyer, not a passenger who had it included.
 *
 * <p>The point of the split is that an attach rate cannot tell a pricing problem from a visibility
 * problem, and the two call for opposite responses.
 */
public enum AncillaryOutcome {

	/** Took it to checkout. */
	BOUGHT,

	/**
	 * The fare already covered it, so there was never a sale to miss. Excluded from the
	 * denominator — counting it would make bag-inclusive fares look like leaking routes.
	 */
	INCLUDED_IN_FARE,

	/** Had it, dropped it once the payment failed. The intent was there; the checkout was not. */
	REMOVED_AFTER_PAY_FAIL,

	/** Picked it up and put it back, with no payment trouble in between. Price or second thoughts. */
	ADDED_REMOVED,

	/** Saw the offer, never added it. Price or presentation. */
	SHOWN_NOT_ADDED,

	/** No offer recorded and nothing added. Either never surfaced, or surfaced and not measured. */
	NOT_SHOWN,

	/**
	 * Booked before offer tracking began, so "never saw it" cannot be claimed. Excluded from the
	 * denominator rather than blamed on visibility: old data must not pay for a young metric.
	 */
	UNTRACKED;

	/** True for the outcomes that take a booking out of the denominator entirely. */
	public boolean isIneligible() {
		return this == INCLUDED_IN_FARE || this == UNTRACKED;
	}
}
