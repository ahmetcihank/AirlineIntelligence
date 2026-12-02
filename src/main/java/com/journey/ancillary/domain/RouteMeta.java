package com.journey.ancillary.domain;

/**
 * What a route is like, for the purpose of deciding who it is fair to compare it against.
 *
 * <p>Haul and market are the cheapest split that makes a comparison defensible. A short leisure
 * route and a long business route sell ancillaries differently for reasons that have nothing to do
 * with how well either is run, so a baseline drawn across both produces a confident number that
 * means nothing.
 */
public record RouteMeta(String route, Haul haul, Market market) {

	public enum Haul {
		DOMESTIC, SHORT, MEDIUM, LONG
	}

	public enum Market {
		LEISURE, BUSINESS, MIXED
	}

	public RouteMeta {
		if (route == null || route.isBlank()) {
			throw new IllegalArgumentException("route cannot be null or blank");
		}
		if (haul == null || market == null) {
			throw new IllegalArgumentException("haul and market are required");
		}
	}

	public boolean comparableTo(RouteMeta other) {
		return other != null && haul == other.haul && market == other.market;
	}
}
