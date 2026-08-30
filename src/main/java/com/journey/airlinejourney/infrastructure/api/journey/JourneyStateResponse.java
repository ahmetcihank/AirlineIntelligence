package com.journey.airlinejourney.infrastructure.api.journey;

import java.time.Instant;

import com.journey.airlinejourney.domain.journey.Journey;
import com.journey.airlinejourney.domain.journey.JourneyStage;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventType;
import com.journey.airlinejourney.domain.journeystate.BasketStatus;
import com.journey.airlinejourney.domain.journeystate.BookingStatus;
import com.journey.airlinejourney.domain.journeystate.PaymentStatus;

/**
 * The persisted state of a journey. {@code lastEventType} / {@code lastEventTime} are {@code null}
 * until the first event is applied.
 */
public record JourneyStateResponse(
		JourneyStage journeyStage,
		BasketStatus basketStatus,
		PaymentStatus paymentStatus,
		BookingStatus bookingStatus,
		JourneyEventType lastEventType,
		Instant lastEventTime,
		Instant startedAt,
		Instant lastUpdatedAt
) {

	public static JourneyStateResponse from(Journey journey) {
		return new JourneyStateResponse(
				journey.getCurrentStage(),
				journey.getBasketStatus(),
				journey.getPaymentStatus(),
				journey.getBookingStatus(),
				journey.getLastEventType(),
				journey.getLastEventTime(),
				journey.getStartedAt(),
				journey.getUpdatedAt()
		);
	}
}
