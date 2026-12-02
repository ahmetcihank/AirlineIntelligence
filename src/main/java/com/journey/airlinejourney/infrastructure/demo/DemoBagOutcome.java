package com.journey.airlinejourney.infrastructure.demo;

/**
 * The bag story a generated booking acts out.
 *
 * <p>Named after the outcomes the ancillary module classifies, but deliberately a separate type:
 * this one describes which events to emit, that one describes what was inferred from them. Keeping
 * them apart is what makes the demo a test of the classifier rather than a restatement of it — the
 * generator never writes an outcome anywhere, it only produces behaviour.
 */
public enum DemoBagOutcome {

	/** Offer shown, bag added, kept to checkout. */
	BOUGHT,

	/** Offer shown, bag added, then removed. Price resistance. */
	ADDED_REMOVED,

	/** Offer shown, bag added, payment fails, bag dropped to get the booking through. */
	REMOVED_AFTER_PAY_FAIL,

	/** Offer shown and ignored. */
	SHOWN_NOT_ADDED,

	/** No offer event at all — the card was never rendered. */
	NOT_SHOWN
}
