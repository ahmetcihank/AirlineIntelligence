package com.journey.ancillary.domain;

/**
 * How much weight a leakage finding can carry.
 *
 * <p>Driven by the two things that can make a gap imaginary: too few bookings behind the rate, and
 * too few peers behind the baseline. Low-confidence findings are still produced — hiding them
 * would make the data look cleaner than it is — but they are kept off the overview, where a number
 * with no caveat attached gets treated as fact.
 */
public enum InsightConfidence {

	HIGH, MEDIUM, LOW;

	public static InsightConfidence of(long eligibleBookings, int peerCount) {
		if (eligibleBookings >= 100 && peerCount >= 6) {
			return HIGH;
		}
		if (eligibleBookings >= 20 && peerCount >= PeerGroup.MINIMUM_PEERS) {
			return MEDIUM;
		}
		return LOW;
	}

	public boolean isReportableOnOverview() {
		return this != LOW;
	}
}
