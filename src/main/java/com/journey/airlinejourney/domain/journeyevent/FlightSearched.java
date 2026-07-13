package com.journey.airlinejourney.domain.journeyevent;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;

public record FlightSearched(
		String journeyId,
		String passengerId,
		FlightContext flightContext,
		ChannelContext channelContext,
		Instant occurredAt,
		String eventId,
		int eventVersion
) implements JourneyEvent {

	public FlightSearched(String journeyId, String passengerId, String origin, String destination,
			LocalDate departureDate, Instant occurredAt) {
		this(journeyId, passengerId, new FlightContext(null, origin, destination, departureDate),
				null, occurredAt, JourneyEventIdentity.newEventId(), 1);
	}

	public FlightSearched {
		JourneyEventIdentity.validate(eventId, eventVersion, passengerId, journeyId, occurredAt);
	}

	@Override
	public JourneyEventType type() {
		return JourneyEventType.FLIGHT_SEARCHED;
	}

	@Override
	public Optional<FlightContext> optionalFlightContext() {
		return Optional.ofNullable(flightContext);
	}

	@Override
	public Optional<ChannelContext> optionalChannelContext() {
		return Optional.ofNullable(channelContext);
	}

	// Backward compatibility delegates
	public String origin() {
		return flightContext != null ? flightContext.origin() : null;
	}

	public String destination() {
		return flightContext != null ? flightContext.destination() : null;
	}

	public LocalDate departureDate() {
		return flightContext != null ? flightContext.departureDate() : null;
	}
}
