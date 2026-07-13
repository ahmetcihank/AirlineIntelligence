package com.journey.airlinejourney.domain.journeyevent;

import java.time.Instant;
import java.util.Optional;

public record PaymentFailed(
		String journeyId,
		String passengerId,
		String failureReason,
		FlightContext flightContext,
		ChannelContext channelContext,
		Instant occurredAt,
		String eventId,
		int eventVersion
) implements JourneyEvent {

	public PaymentFailed(String journeyId, String passengerId, String failureReason, Instant occurredAt) {
		this(journeyId, passengerId, failureReason, null, null, occurredAt, JourneyEventIdentity.newEventId(), 1);
	}

	public PaymentFailed(String journeyId, String passengerId, String failureReason,
			Instant occurredAt, String eventId, int eventVersion) {
		this(journeyId, passengerId, failureReason, null, null, occurredAt, eventId, eventVersion);
	}

	public PaymentFailed {
		JourneyEventIdentity.validate(eventId, eventVersion, passengerId, journeyId, occurredAt);
	}

	@Override
	public JourneyEventType type() {
		return JourneyEventType.PAYMENT_FAILED;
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
