package com.journey.airlinejourney.domain.journeyevent;

import java.time.Instant;
import java.util.Optional;

public record BookingCreated(
		String journeyId,
		String passengerId,
		String bookingReference,
		OfferContext offer,
		FlightContext flightContext,
		ChannelContext channelContext,
		Instant occurredAt,
		String eventId,
		int eventVersion
) implements JourneyEvent {

	public BookingCreated(String journeyId, String passengerId, String bookingReference, Instant occurredAt) {
		this(journeyId, passengerId, bookingReference, null, null, null, occurredAt,
				JourneyEventIdentity.newEventId(), 1);
	}

	public BookingCreated(String journeyId, String passengerId, String bookingReference,
			Instant occurredAt, String eventId, int eventVersion) {
		this(journeyId, passengerId, bookingReference, null, null, null, occurredAt, eventId, eventVersion);
	}

	/**
	 * Without an offer. Kept so that every producer that predates fare-family capture still
	 * compiles and behaves exactly as before; such a booking simply leaves the journey's fare
	 * family to whatever the last viewed offer established.
	 */
	public BookingCreated(String journeyId, String passengerId, String bookingReference,
			FlightContext flightContext, ChannelContext channelContext, Instant occurredAt,
			String eventId, int eventVersion) {
		this(journeyId, passengerId, bookingReference, null, flightContext, channelContext, occurredAt,
				eventId, eventVersion);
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

	/**
	 * The fare actually bought. It outranks anything viewed earlier: a passenger who browsed FLEX
	 * and then booked BASIC has no bag included, and crediting the browsed fare would wrongly
	 * excuse the missing attach.
	 */
	@Override
	public Optional<OfferContext> optionalOfferContext() {
		return Optional.ofNullable(offer);
	}
}
