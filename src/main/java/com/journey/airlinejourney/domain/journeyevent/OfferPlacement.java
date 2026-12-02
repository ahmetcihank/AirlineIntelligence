package com.journey.airlinejourney.domain.journeyevent;

/**
 * Where in the funnel an ancillary offer was put in front of the passenger.
 *
 * <p>Captured but not yet acted on. It exists so that "is the bag better sold at checkout or on
 * the seat map" becomes a question the stored history can already answer, instead of one that
 * needs a new event and three months of fresh data.
 */
public enum OfferPlacement {
	CHECKOUT,
	SEAT_MAP,
	POST_BOOKING,
	UNKNOWN
}
