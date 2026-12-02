package com.journey.airlinejourney.domain.journeyevent;

import java.time.Instant;
import java.util.Optional;

public sealed interface JourneyEvent permits FlightSearched, OfferViewed, ProductAddedToBasket,
		ProductRemovedFromBasket, PaymentFailed, CheckoutAbandoned, BookingCreated,
		AncillaryOfferShown {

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

	/**
	 * The offer the passenger was looking at, where the event carries one. Only the events that
	 * establish which fare was chosen ({@code OFFER_VIEWED}, {@code BOOKING_CREATED}) return a
	 * value; it is what the journey's fare family is captured from.
	 */
	default Optional<OfferContext> optionalOfferContext() {
		return Optional.empty();
	}
}
