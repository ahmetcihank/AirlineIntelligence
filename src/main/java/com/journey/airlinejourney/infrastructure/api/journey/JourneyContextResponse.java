package com.journey.airlinejourney.infrastructure.api.journey;

import java.time.LocalDate;

import com.journey.airlinejourney.domain.journey.Journey;
import com.journey.airlinejourney.domain.journeyevent.ChannelContext;
import com.journey.airlinejourney.domain.journeyevent.FlightContext;
import com.journey.airlinejourney.domain.journeyevent.SalesChannel;

/**
 * The flight and channel context captured on the journey. Every field is nullable: a journey may
 * have neither context yet, and {@code flightKey} is {@code null} unless both the flight number and
 * the departure date are known (see {@link FlightContext#flightKey()}).
 */
public record JourneyContextResponse(
		String flightKey,
		String flightNumber,
		String origin,
		String destination,
		LocalDate departureDate,
		SalesChannel salesChannel
) {

	public static JourneyContextResponse from(Journey journey) {
		FlightContext flight = journey.getFlightContext().orElse(null);
		SalesChannel salesChannel = journey.getChannelContext().map(ChannelContext::salesChannel).orElse(null);

		if (flight == null) {
			return new JourneyContextResponse(null, null, null, null, null, salesChannel);
		}

		return new JourneyContextResponse(
				flight.flightKey(),
				flight.flightNumber(),
				flight.origin(),
				flight.destination(),
				flight.departureDate(),
				salesChannel
		);
	}
}
