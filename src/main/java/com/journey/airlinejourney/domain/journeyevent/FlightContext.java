package com.journey.airlinejourney.domain.journeyevent;

import java.time.LocalDate;

public record FlightContext(
		String flightNumber,
		String origin,
		String destination,
		LocalDate departureDate
) {

	public String routeKey() {
		return origin + "-" + destination;
	}

	/**
	 * Returns a non-null key when both flight number and departure date are known.
	 * Partial flight contexts (e.g. from a flight search before a flight is selected)
	 * may lack a flight number and therefore do not produce a meaningful flight key.
	 */
	public String flightKey() {
		if (flightNumber == null || flightNumber.isBlank() || departureDate == null) {
			return null;
		}
		return flightNumber + "::" + departureDate;
	}
}
