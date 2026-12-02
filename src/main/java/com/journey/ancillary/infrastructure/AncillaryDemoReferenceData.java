package com.journey.ancillary.infrastructure;

import java.time.Instant;
import java.util.List;

import com.journey.airlinejourney.domain.journeyevent.ProductType;
import com.journey.ancillary.domain.RouteMeta;

/**
 * The reference data the demo needs in order to mean anything.
 *
 * <p>Public so that the tests which pin the demo's story assert against this table rather than
 * against a copy of it; a copy would keep passing after the real one drifted.
 *
 * <p>Declared once, written into whichever store the active profile uses. None of it is derived
 * from events — in a real airline it comes from the commercial team — so the demo has to state it
 * explicitly, and stating it in one place keeps the two profiles telling the same story.
 */
public final class AncillaryDemoReferenceData {

	/**
	 * FLEX and BUSINESS already carry a bag. Without this the demo's bag-inclusive bookings would
	 * be counted as missed sales, and roughly a fifth of every route's apparent leakage would be
	 * an artefact of the fare mix.
	 */
	public static final List<FareFamily> FARE_FAMILIES = List.of(
			new FareFamily("BASIC", List.of()),
			new FareFamily("FLEX", List.of(ProductType.BAG)),
			new FareFamily("BUSINESS", List.of(ProductType.BAG, ProductType.SEAT)));

	/**
	 * Six comparable short-haul mixed routes, so the leaking one has five peers where a median
	 * needs four — enough slack that one quiet band does not take the baseline away. SAW-FRA is deliberately the only leisure route: it has no comparable peer at all, and
	 * the report has to say so rather than quietly comparing it against business traffic.
	 */
	public static final List<RouteMeta> ROUTES = List.of(
			new RouteMeta("IST-LHR", RouteMeta.Haul.SHORT, RouteMeta.Market.MIXED),
			new RouteMeta("IST-AMS", RouteMeta.Haul.SHORT, RouteMeta.Market.MIXED),
			new RouteMeta("IST-CDG", RouteMeta.Haul.SHORT, RouteMeta.Market.MIXED),
			new RouteMeta("IST-FRA", RouteMeta.Haul.SHORT, RouteMeta.Market.MIXED),
			new RouteMeta("IST-MAD", RouteMeta.Haul.SHORT, RouteMeta.Market.MIXED),
			new RouteMeta("IST-VIE", RouteMeta.Haul.SHORT, RouteMeta.Market.MIXED),
			new RouteMeta("SAW-FRA", RouteMeta.Haul.SHORT, RouteMeta.Market.LEISURE));

	/**
	 * Sixty days before the demo's departure. Journeys that booked earlier emit no offer event, so
	 * the whole 61+ band comes back UNTRACKED — a visible, explainable example of the system
	 * refusing to blame a gap on visibility it was not yet measuring.
	 */
	public static final Instant OFFER_TRACKING_SINCE = Instant.parse("2026-06-16T00:00:00Z");

	private AncillaryDemoReferenceData() {
	}

	public record FareFamily(String name, List<ProductType> includes) {
	}
}
