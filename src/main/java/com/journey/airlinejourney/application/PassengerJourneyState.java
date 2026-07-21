package com.journey.airlinejourney.application;

import java.time.Instant;
import java.util.Optional;

import com.journey.airlinejourney.domain.journey.Journey;
import com.journey.airlinejourney.domain.journey.JourneyStage;
import com.journey.airlinejourney.domain.journeyevent.ChannelContext;
import com.journey.airlinejourney.domain.journeyevent.FlightContext;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventType;
import com.journey.airlinejourney.domain.journeyevent.ProductContext;
import com.journey.airlinejourney.domain.journeystate.BasketStatus;
import com.journey.airlinejourney.domain.journeystate.BookingStatus;
import com.journey.airlinejourney.domain.journeystate.PaymentStatus;

public class PassengerJourneyState {

	private final String passengerId;
	private final String journeyId;
	private final JourneyStage currentStage;
	private final BasketStatus basketStatus;
	private final PaymentStatus paymentStatus;
	private final BookingStatus bookingStatus;
	private final JourneyEventType lastEventType;
	private final Instant lastEventTime;
	private final Instant updatedAt;
	private final FlightContext flightContext;
	private final ProductContext lastProductContext;
	private final ChannelContext channelContext;

	public PassengerJourneyState(String passengerId, String journeyId, JourneyStage currentStage,
			BasketStatus basketStatus, PaymentStatus paymentStatus, BookingStatus bookingStatus,
			JourneyEventType lastEventType, Instant lastEventTime, Instant updatedAt) {
		this(passengerId, journeyId, currentStage, basketStatus, paymentStatus, bookingStatus,
				lastEventType, lastEventTime, updatedAt, null, null, null);
	}

	public PassengerJourneyState(String passengerId, String journeyId, JourneyStage currentStage,
			BasketStatus basketStatus, PaymentStatus paymentStatus, BookingStatus bookingStatus,
			JourneyEventType lastEventType, Instant lastEventTime, Instant updatedAt,
			FlightContext flightContext, ProductContext lastProductContext, ChannelContext channelContext) {
		if (passengerId == null || passengerId.isBlank()) {
			throw new IllegalArgumentException("passengerId cannot be null or blank");
		}
		if (journeyId == null || journeyId.isBlank()) {
			throw new IllegalArgumentException("journeyId cannot be null or blank");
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
		this.passengerId = passengerId;
		this.journeyId = journeyId;
		this.currentStage = currentStage;
		this.basketStatus = basketStatus;
		this.paymentStatus = paymentStatus;
		this.bookingStatus = bookingStatus;
		this.lastEventType = lastEventType;
		this.lastEventTime = lastEventTime;
		this.updatedAt = updatedAt;
		this.flightContext = flightContext;
		this.lastProductContext = lastProductContext;
		this.channelContext = channelContext;
	}

	public static PassengerJourneyState initial(String passengerId, String journeyId, Instant updatedAt) {
		return new PassengerJourneyState(passengerId, journeyId, JourneyStage.SEARCHING, BasketStatus.EMPTY,
				PaymentStatus.NOT_STARTED, BookingStatus.NOT_BOOKED, null, null, updatedAt);
	}

	public static PassengerJourneyState fromJourney(Journey journey) {
		if (journey == null) {
			throw new IllegalArgumentException("journey cannot be null");
		}
		return new PassengerJourneyState(
				journey.getPassengerId(), journey.getJourneyId(),
				journey.getCurrentStage(), journey.getBasketStatus(),
				journey.getPaymentStatus(), journey.getBookingStatus(),
				journey.getLastEventType(), journey.getLastEventTime(),
				journey.getUpdatedAt(),
				journey.getFlightContext().orElse(null),
				journey.getLastProductContext().orElse(null),
				journey.getChannelContext().orElse(null));
	}

	public String getPassengerId() {
		return passengerId;
	}

	public String getJourneyId() {
		return journeyId;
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

	public Optional<FlightContext> getFlightContext() {
		return Optional.ofNullable(flightContext);
	}

	public Optional<ProductContext> getLastProductContext() {
		return Optional.ofNullable(lastProductContext);
	}

	public Optional<ChannelContext> getChannelContext() {
		return Optional.ofNullable(channelContext);
	}
}
