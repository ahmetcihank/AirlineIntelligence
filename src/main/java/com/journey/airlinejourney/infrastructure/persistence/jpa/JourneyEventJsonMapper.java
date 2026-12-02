package com.journey.airlinejourney.infrastructure.persistence.jpa;

import com.journey.airlinejourney.domain.journeyevent.AncillaryOfferShown;
import com.journey.airlinejourney.domain.journeyevent.BookingCreated;
import com.journey.airlinejourney.domain.journeyevent.CheckoutAbandoned;
import com.journey.airlinejourney.domain.journeyevent.FlightSearched;
import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventType;
import com.journey.airlinejourney.domain.journeyevent.OfferViewed;
import com.journey.airlinejourney.domain.journeyevent.PaymentFailed;
import com.journey.airlinejourney.domain.journeyevent.ProductAddedToBasket;
import com.journey.airlinejourney.domain.journeyevent.ProductRemovedFromBasket;

import org.springframework.stereotype.Component;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * Serializes the sealed {@link JourneyEvent} hierarchy to/from JSON for the {@code payload}
 * column, dispatching to the concrete record type on read via the stored {@link JourneyEventType}.
 */
@Component
public class JourneyEventJsonMapper {

	private final ObjectMapper objectMapper;

	public JourneyEventJsonMapper(ObjectMapper objectMapper) {
		this.objectMapper = objectMapper;
	}

	public String toJson(JourneyEvent event) {
		try {
			return objectMapper.writeValueAsString(event);
		}
		catch (JacksonException ex) {
			throw new IllegalStateException("Failed to serialize journey event " + event.getEventId(), ex);
		}
	}

	public JourneyEvent fromJson(JourneyEventType type, String json) {
		try {
			return objectMapper.readValue(json, concreteType(type));
		}
		catch (JacksonException ex) {
			throw new IllegalStateException("Failed to deserialize journey event of type " + type, ex);
		}
	}

	private Class<? extends JourneyEvent> concreteType(JourneyEventType type) {
		return switch (type) {
			case FLIGHT_SEARCHED -> FlightSearched.class;
			case OFFER_VIEWED -> OfferViewed.class;
			case PRODUCT_ADDED_TO_BASKET -> ProductAddedToBasket.class;
			case PRODUCT_REMOVED_FROM_BASKET -> ProductRemovedFromBasket.class;
			case PAYMENT_FAILED -> PaymentFailed.class;
			case CHECKOUT_ABANDONED -> CheckoutAbandoned.class;
			case BOOKING_CREATED -> BookingCreated.class;
			case ANCILLARY_OFFER_SHOWN -> AncillaryOfferShown.class;
		};
	}
}
