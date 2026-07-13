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

	public String flightKey() {
		return flightNumber + "::" + departureDate;
	}
}
