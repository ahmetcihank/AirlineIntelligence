package com.journey.ancillary.domain;

import java.time.Instant;

/**
 * When ancillary offer tracking began.
 *
 * <p>A metric that distinguishes "never saw the offer" from "saw it and declined" is only honest
 * from the day the offer event started flowing. Bookings before that are marked UNTRACKED and left
 * out of the denominator instead of being counted as a visibility failure that may never have
 * happened.
 */
public interface AncillaryTrackingConfig {

	Instant offerTrackingSince();
}
