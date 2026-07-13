package com.journey.airlinejourney.domain.journeyevent;

import java.time.Instant;
import java.util.Optional;

public sealed interface JourneyEvent permits FlightSearched, OfferViewed, ProductAddedToBasket,
		ProductRemovedFromBasket, PaymentFailed, CheckoutAbandoned, BookingCreated {

	String eventId();

	int eventVersion();

	JourneyEventType type();

	String journeyId();

	String passengerId();

	Instant occurredAt();

	default String getEventId() {
		return eventId();
	}

	default int getEventVersion() {
		return eventVersion();
	}

	default JourneyEventType getType() {
		return type();
	}

	default String getJourneyId() {
		return journeyId();
	}

	default String getPassengerId() {
		return passengerId();
	}

	default Instant getOccurredAt() {
		return occurredAt();
	}

	default Optional<FlightContext> optionalFlightContext() {
		return Optional.empty();
	}

	default Optional<ProductContext> optionalProductContext() {
		return Optional.empty();
	}

	default Optional<ChannelContext> optionalChannelContext() {
		return Optional.empty();
	}
}
