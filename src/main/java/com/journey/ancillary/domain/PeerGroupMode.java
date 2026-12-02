package com.journey.ancillary.domain;

/** How a route's peers were chosen, reported so a caller can judge the baseline. */
public enum PeerGroupMode {

	/** Same haul and market: a like-for-like comparison. */
	ROUTE_META,

	/**
	 * Every other route, because the route classification is missing or does not cover this route.
	 * Still useful, but the baseline mixes unlike routes and the response says so.
	 */
	ALL
}
