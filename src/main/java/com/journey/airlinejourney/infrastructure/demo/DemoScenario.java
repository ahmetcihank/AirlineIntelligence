package com.journey.airlinejourney.infrastructure.demo;

import com.journey.airlinejourney.domain.journeyevent.FlightContext;

/**
 * Configuration model describing one demo flight: how many journeys of each shape it produces and
 * how it sells ancillaries. This is a demo/infrastructure support type, deliberately kept out of
 * the core domain model — it carries no domain behaviour and no invariants beyond simple data.
 *
 * <p>There is no base time. Journeys are placed by drawing a days-to-departure value from the
 * {@link BookingCurve} and counting back from the flight's departure date, so the scenario spans
 * the weeks before the flight rather than a single hour. That spread is what gives the ancillary
 * bucket layer a DTD axis to show.
 *
 * @param flightContext     flight the generated journeys belong to (must carry a flight number and
 *                          departure date so a {@code flightKey} can be derived)
 * @param ancillaryProfile  how often bookings on this flight take a bag, and at what price
 */
public record DemoScenario(
		String scenarioName,
		FlightContext flightContext,
		AncillaryProfile ancillaryProfile,
		int successfulJourneys,
		int paymentFrictionJourneys,
		int baggageAbandonmentJourneys,
		int seatAbandonmentJourneys) {

	public DemoScenario {
		if (flightContext == null || flightContext.departureDate() == null) {
			throw new IllegalArgumentException("scenario needs a flight with a departure date");
		}
		if (ancillaryProfile == null) {
			throw new IllegalArgumentException("ancillaryProfile cannot be null");
		}
	}

	public int totalJourneys() {
		return successfulJourneys + paymentFrictionJourneys + baggageAbandonmentJourneys + seatAbandonmentJourneys;
	}

	public String flightNumber() {
		return flightContext.flightNumber();
	}
}
