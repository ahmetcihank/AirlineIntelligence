package com.journey.airlinejourney.domain.journeyevent;

import java.time.Instant;
import java.util.Optional;

public record CheckoutAbandoned(
		String journeyId,
		String passengerId,
		String reason,
		FlightContext flightContext,
		ChannelContext channelContext,
		Instant occurredAt,
		String eventId,
		int eventVersion
) implements JourneyEvent {

	public CheckoutAbandoned(String journeyId, String passengerId, String reason, Instant occurredAt) {
		this(journeyId, passengerId, reason, null, null, occurredAt, JourneyEventIdentity.newEventId(), 1);
	}

	public CheckoutAbandoned(String journeyId, String passengerId, String reason,
			Instant occurredAt, String eventId, int eventVersion) {
		this(journeyId, passengerId, reason, null, null, occurredAt, eventId, eventVersion);
	}

	public CheckoutAbandoned {
		JourneyEventIdentity.validate(eventId, eventVersion, passengerId, journeyId, occurredAt);
	}

	@Override
	public JourneyEventType type() {
		return JourneyEventType.CHECKOUT_ABANDONED;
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
