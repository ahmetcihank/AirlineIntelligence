package com.journey.airlinejourney.domain.journeyevent;

import java.time.Instant;
import java.util.Optional;

public record ProductRemovedFromBasket(
		String journeyId,
		String passengerId,
		ProductContext product,
		FlightContext flightContext,
		ChannelContext channelContext,
		Instant occurredAt,
		String eventId,
		int eventVersion
) implements JourneyEvent {

	public ProductRemovedFromBasket(String journeyId, String passengerId, ProductContext product, Instant occurredAt) {
		this(journeyId, passengerId, product, null, null, occurredAt, JourneyEventIdentity.newEventId(), 1);
	}

	public ProductRemovedFromBasket(String journeyId, String passengerId, ProductContext product,
			Instant occurredAt, String eventId, int eventVersion) {
		this(journeyId, passengerId, product, null, null, occurredAt, eventId, eventVersion);
	}

	public ProductRemovedFromBasket {
		JourneyEventIdentity.validate(eventId, eventVersion, passengerId, journeyId, occurredAt);
	}

	@Override
	public JourneyEventType type() {
		return JourneyEventType.PRODUCT_REMOVED_FROM_BASKET;
	}

	@Override
	public Optional<FlightContext> optionalFlightContext() {
		return Optional.ofNullable(flightContext);
	}

	@Override
	public Optional<ProductContext> optionalProductContext() {
		return Optional.ofNullable(product);
	}

	@Override
	public Optional<ChannelContext> optionalChannelContext() {
		return Optional.ofNullable(channelContext);
	}
}
