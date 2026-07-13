package com.journey.airlinejourney.domain.journeyevent;

import java.time.Instant;
import java.util.Optional;

public record BookingCreated(
		String journeyId,
		String passengerId,
		String bookingReference,
		FlightContext flightContext,
		ChannelContext channelContext,
		Instant occurredAt,
		String eventId,
		int eventVersion
) implements JourneyEvent {

	public BookingCreated(String journeyId, String passengerId, String bookingReference, Instant occurredAt) {
		this(journeyId, passengerId, bookingReference, null, null, occurredAt, JourneyEventIdentity.newEventId(), 1);
	}

	public BookingCreated(String journeyId, String passengerId, String bookingReference,
			Instant occurredAt, String eventId, int eventVersion) {
		this(journeyId, passengerId, bookingReference, null, null, occurredAt, eventId, eventVersion);
	}

	public BookingCreated {
		JourneyEventIdentity.validate(eventId, eventVersion, passengerId, journeyId, occurredAt);
	}

	@Override
	public JourneyEventType type() {
		return JourneyEventType.BOOKING_CREATED;
	}

	@Override
	public Optional<FlightContext> optionalFlightContext() {
		return Optional.ofNullable(flightContext);
	}

	@Override
	public Optional<ChannelContext> optionalChannelContext() {
		return Optional.ofNullable(channelContext);
	}
}
