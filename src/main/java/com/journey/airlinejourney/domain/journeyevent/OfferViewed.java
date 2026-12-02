package com.journey.airlinejourney.domain.journeyevent;

import java.time.Instant;
import java.util.Optional;

public record OfferViewed(
		String journeyId,
		String passengerId,
		OfferContext offer,
		FlightContext flightContext,
		ChannelContext channelContext,
		Instant occurredAt,
		String eventId,
		int eventVersion
) implements JourneyEvent {

	public OfferViewed(String journeyId, String passengerId, OfferContext offer, Instant occurredAt) {
		this(journeyId, passengerId, offer, null, null, occurredAt, JourneyEventIdentity.newEventId(), 1);
	}

	public OfferViewed(String journeyId, String passengerId, OfferContext offer, Instant occurredAt,
			String eventId, int eventVersion) {
		this(journeyId, passengerId, offer, null, null, occurredAt, eventId, eventVersion);
	}

	public OfferViewed {
		JourneyEventIdentity.validate(eventId, eventVersion, passengerId, journeyId, occurredAt);
	}

	@Override
	public JourneyEventType type() {
		return JourneyEventType.OFFER_VIEWED;
	}

	@Override
	public Optional<FlightContext> optionalFlightContext() {
		return Optional.ofNullable(flightContext);
	}

	@Override
	public Optional<ChannelContext> optionalChannelContext() {
		return Optional.ofNullable(channelContext);
	}

	@Override
	public Optional<OfferContext> optionalOfferContext() {
		return Optional.ofNullable(offer);
	}
}
