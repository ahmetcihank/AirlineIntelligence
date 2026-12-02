package com.journey.airlinejourney.infrastructure.demo;

/**
 * The fares the demo sells. FLEX and BUSINESS already include a bag, so their bookings are not
 * missed bag sales — they are what the ancillary denominator has to exclude to stay honest.
 */
public enum DemoFareFamily {

	BASIC,
	FLEX,
	BUSINESS;

	/** Shares of the booking mix, as cumulative thresholds over a 0-99 roll. */
	static final int BASIC_THRESHOLD = 80;
	static final int FLEX_THRESHOLD = 95;

	static DemoFareFamily of(int roll) {
		if (roll < BASIC_THRESHOLD) {
			return BASIC;
		}
		return roll < FLEX_THRESHOLD ? FLEX : BUSINESS;
	}

	/** Whether this fare already covers the bag, so no bag is ever added on top. */
	public boolean includesBag() {
		return this != BASIC;
	}
}
