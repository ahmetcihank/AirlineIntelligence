package com.journey.airlinejourney.domain.journey;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;

import com.journey.airlinejourney.domain.journeyevent.ChannelContext;
import com.journey.airlinejourney.domain.journeyevent.FlightContext;
import com.journey.airlinejourney.domain.journeyevent.FlightSearched;
import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventType;
import com.journey.airlinejourney.domain.journeyevent.ProductContext;
import com.journey.airlinejourney.domain.journeystate.BasketStatus;
import com.journey.airlinejourney.domain.journeystate.BookingStatus;
import com.journey.airlinejourney.domain.journeystate.PaymentStatus;

public class Journey {

	private final String journeyId;
	private final String passengerId;
	private FlightContext flightContext;
	private ChannelContext channelContext;
	private ProductContext lastProductContext;
	private String fareFamily;
	private String cabin;
	private Instant lastAncillaryOfferAt;
	private final Instant startedAt;
	private JourneyStage currentStage;
	private BasketStatus basketStatus;
	private PaymentStatus paymentStatus;
	private BookingStatus bookingStatus;
	private JourneyEventType lastEventType;
	private Instant lastEventTime;
	private Instant updatedAt;

	private Journey(String journeyId, String passengerId, FlightContext flightContext,
				   ChannelContext channelContext, ProductContext lastProductContext,
				   Instant startedAt, JourneyStage currentStage,
				   BasketStatus basketStatus, PaymentStatus paymentStatus, BookingStatus bookingStatus,
				   JourneyEventType lastEventType, Instant lastEventTime, Instant updatedAt,
				   String fareFamily, String cabin, Instant lastAncillaryOfferAt) {
		if (journeyId == null || journeyId.isBlank()) {
			throw new IllegalArgumentException("journeyId cannot be null or blank");
		}
		if (passengerId == null || passengerId.isBlank()) {
			throw new IllegalArgumentException("passengerId cannot be null or blank");
		}
		if (flightContext != null && flightContext.origin() != null && flightContext.destination() != null
				&& flightContext.origin().equalsIgnoreCase(flightContext.destination())) {
			throw new IllegalArgumentException("origin and destination cannot be the same");
		}
		if (startedAt == null) {
			throw new IllegalArgumentException("startedAt cannot be null");
		}
		if (currentStage == null) {
			throw new IllegalArgumentException("currentStage cannot be null");
		}
		if (basketStatus == null) {
			throw new IllegalArgumentException("basketStatus cannot be null");
		}
		if (paymentStatus == null) {
			throw new IllegalArgumentException("paymentStatus cannot be null");
		}
		if (bookingStatus == null) {
			throw new IllegalArgumentException("bookingStatus cannot be null");
		}
		if (updatedAt == null) {
			throw new IllegalArgumentException("updatedAt cannot be null");
		}
		this.journeyId = journeyId;
		this.passengerId = passengerId;
		this.flightContext = flightContext;
		this.channelContext = channelContext;
		this.lastProductContext = lastProductContext;
		this.startedAt = startedAt;
		this.currentStage = currentStage;
		this.basketStatus = basketStatus;
		this.paymentStatus = paymentStatus;
		this.bookingStatus = bookingStatus;
		this.lastEventType = lastEventType;
		this.lastEventTime = lastEventTime;
		this.updatedAt = updatedAt;
		this.fareFamily = fareFamily;
		this.cabin = cabin;
		this.lastAncillaryOfferAt = lastAncillaryOfferAt;
	}

	// Factory Methods

	public static Journey startFromSearch(FlightSearched event) {
		if (event == null) {
			throw new IllegalArgumentException("event cannot be null");
		}
		return new Journey(event.journeyId(), event.passengerId(),
				event.optionalFlightContext().orElse(null),
				event.optionalChannelContext().orElse(null),
				null,
				event.occurredAt(), JourneyStage.SEARCHING,
				BasketStatus.EMPTY, PaymentStatus.NOT_STARTED, BookingStatus.NOT_BOOKED,
				null, null, event.occurredAt(), null, null, null);
	}

	public static Journey start(String journeyId, String passengerId, Instant occurredAt) {
		if (journeyId == null || journeyId.isBlank()) {
			throw new IllegalArgumentException("journeyId cannot be null or blank");
		}
		if (passengerId == null || passengerId.isBlank()) {
			throw new IllegalArgumentException("passengerId cannot be null or blank");
		}
		if (occurredAt == null) {
			throw new IllegalArgumentException("occurredAt cannot be null");
		}
		return new Journey(journeyId, passengerId,
				null, null, null,
				occurredAt, JourneyStage.SEARCHING,
				BasketStatus.EMPTY, PaymentStatus.NOT_STARTED, BookingStatus.NOT_BOOKED,
				null, null, occurredAt, null, null, null);
	}

	public static Journey createPending(String journeyId, String passengerId, Instant occurredAt) {
		return start(journeyId, passengerId, occurredAt);
	}

	public static Journey rehydrate(String journeyId, String passengerId, FlightContext flightContext,
			ChannelContext channelContext, ProductContext lastProductContext,
			Instant startedAt, JourneyStage currentStage,
			BasketStatus basketStatus, PaymentStatus paymentStatus, BookingStatus bookingStatus,
			JourneyEventType lastEventType, Instant lastEventTime, Instant updatedAt) {
		return rehydrate(journeyId, passengerId, flightContext, channelContext, lastProductContext,
				startedAt, currentStage, basketStatus, paymentStatus, bookingStatus,
				lastEventType, lastEventTime, updatedAt, null, null, null);
	}

	public static Journey rehydrate(String journeyId, String passengerId, FlightContext flightContext,
			ChannelContext channelContext, ProductContext lastProductContext,
			Instant startedAt, JourneyStage currentStage,
			BasketStatus basketStatus, PaymentStatus paymentStatus, BookingStatus bookingStatus,
			JourneyEventType lastEventType, Instant lastEventTime, Instant updatedAt,
			String fareFamily, String cabin, Instant lastAncillaryOfferAt) {
		return new Journey(journeyId, passengerId, flightContext, channelContext, lastProductContext,
				startedAt, currentStage, basketStatus, paymentStatus, bookingStatus,
				lastEventType, lastEventTime, updatedAt, fareFamily, cabin, lastAncillaryOfferAt);
	}

	// Domain Behaviors

	public void apply(JourneyEvent event) {
		if (event == null) {
			throw new IllegalArgumentException("event cannot be null");
		}

		// Capture context from event — only update if present (don't erase existing)
		event.optionalFlightContext().ifPresent(ctx -> this.flightContext = ctx);
		event.optionalProductContext().ifPresent(ctx -> this.lastProductContext = ctx);
		event.optionalChannelContext().ifPresent(ctx -> this.channelContext = ctx);
		captureOffer(event);

		switch (event.getType()) {
			case FLIGHT_SEARCHED -> handleFlightSearched(event);
			case OFFER_VIEWED -> handleOfferViewed(event);
			case PRODUCT_ADDED_TO_BASKET -> handleProductAddedToBasket(event);
			case PRODUCT_REMOVED_FROM_BASKET -> handleProductRemovedFromBasket(event);
			case PAYMENT_FAILED -> handlePaymentFailed(event);
			case CHECKOUT_ABANDONED -> handleCheckoutAbandoned(event);
			case BOOKING_CREATED -> handleBookingCreated(event);
			case ANCILLARY_OFFER_SHOWN -> handleAncillaryOfferShown(event);
		}
	}

	/**
	 * Remembers which fare the passenger is on, because that decides whether an ancillary was ever
	 * theirs to buy — a bag included in the fare is not a missed sale.
	 *
	 * <p>The booked fare outranks a browsed one. Events arrive in order, so a booking's offer
	 * naturally lands last; the guard only stops a passenger who keeps browsing fares *after*
	 * booking from overwriting what they actually bought.
	 */
	private void captureOffer(JourneyEvent event) {
		if (event.getType() == JourneyEventType.OFFER_VIEWED && bookingStatus == BookingStatus.BOOKED) {
			return;
		}
		event.optionalOfferContext().ifPresent(offer -> {
			offer.fareFamily().ifPresent(value -> this.fareFamily = value);
			offer.cabin().ifPresent(value -> this.cabin = value);
		});
	}

	// Getters

	public String getJourneyId() {
		return journeyId;
	}

	public String getPassengerId() {
		return passengerId;
	}

	public Optional<FlightContext> getFlightContext() {
		return Optional.ofNullable(flightContext);
	}

	public Optional<ChannelContext> getChannelContext() {
		return Optional.ofNullable(channelContext);
	}

	public Optional<ProductContext> getLastProductContext() {
		return Optional.ofNullable(lastProductContext);
	}

	// Backward compatibility delegates for origin/destination/departureDate
	public String getOrigin() {
		return flightContext != null ? flightContext.origin() : null;
	}

	public String getDestination() {
		return flightContext != null ? flightContext.destination() : null;
	}

	public LocalDate getDepartureDate() {
		return flightContext != null ? flightContext.departureDate() : null;
	}

	public String getChannel() {
		return channelContext != null ? channelContext.salesChannel().name() : null;
	}

	public Instant getStartedAt() {
		return startedAt;
	}

	public JourneyStage getCurrentStage() {
		return currentStage;
	}

	public BasketStatus getBasketStatus() {
		return basketStatus;
	}

	public PaymentStatus getPaymentStatus() {
		return paymentStatus;
	}

	public BookingStatus getBookingStatus() {
		return bookingStatus;
	}

	public JourneyEventType getLastEventType() {
		return lastEventType;
	}

	public Instant getLastEventTime() {
		return lastEventTime;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

	public Optional<String> getFareFamily() {
		return Optional.ofNullable(fareFamily);
	}

	public Optional<String> getCabin() {
		return Optional.ofNullable(cabin);
	}

	public Optional<Instant> getLastAncillaryOfferAt() {
		return Optional.ofNullable(lastAncillaryOfferAt);
	}

	// Private Event Handlers

	private void handleFlightSearched(JourneyEvent event) {
		this.currentStage = JourneyStage.SEARCHING;
		markLastEvent(event);
	}

	private void handleOfferViewed(JourneyEvent event) {
		this.currentStage = JourneyStage.EVALUATING_OFFER;
		markLastEvent(event);
	}

	private void handleProductAddedToBasket(JourneyEvent event) {
		this.currentStage = JourneyStage.BUILDING_BASKET;
		this.basketStatus = BasketStatus.HAS_ITEMS;
		markLastEvent(event);
	}

	private void handleProductRemovedFromBasket(JourneyEvent event) {
		this.basketStatus = BasketStatus.UPDATED;
		markLastEvent(event);
	}

	private void handlePaymentFailed(JourneyEvent event) {
		this.currentStage = JourneyStage.PAYMENT_ISSUE;
		this.paymentStatus = PaymentStatus.FAILED;
		markLastEvent(event);
	}

	private void handleCheckoutAbandoned(JourneyEvent event) {
		this.currentStage = JourneyStage.ABANDONED;
		this.basketStatus = BasketStatus.ABANDONED;
		markLastEvent(event);
	}

	private void handleBookingCreated(JourneyEvent event) {
		this.currentStage = JourneyStage.BOOKED;
		this.bookingStatus = BookingStatus.BOOKED;
		markLastEvent(event);
	}

	/**
	 * A display changes nothing about where the passenger is. It moves no stage and touches no
	 * status — recording it as progress would make a rendered card look like intent.
	 */
	private void handleAncillaryOfferShown(JourneyEvent event) {
		this.lastAncillaryOfferAt = event.getOccurredAt();
		markLastEvent(event);
	}

	private void markLastEvent(JourneyEvent event) {
		this.lastEventType = event.getType();
		this.lastEventTime = event.getOccurredAt();
		this.updatedAt = event.getOccurredAt();
	}

	@Override
	public boolean equals(Object o) {
		if (this == o) return true;
		if (o == null || getClass() != o.getClass()) return false;
		Journey journey = (Journey) o;
		return Objects.equals(journeyId, journey.journeyId);
	}

	@Override
	public int hashCode() {
		return Objects.hash(journeyId);
	}

	@Override
	public String toString() {
		return "Journey{" +
				"journeyId='" + journeyId + '\'' +
				", passengerId='" + passengerId + '\'' +
				", flightContext=" + flightContext +
				", channelContext=" + channelContext +
				", startedAt=" + startedAt +
				", currentStage=" + currentStage +
				", basketStatus=" + basketStatus +
				", paymentStatus=" + paymentStatus +
				", bookingStatus=" + bookingStatus +
				'}';
	}
}
