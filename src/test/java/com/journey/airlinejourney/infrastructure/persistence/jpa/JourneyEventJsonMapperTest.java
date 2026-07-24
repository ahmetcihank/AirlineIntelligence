package com.journey.airlinejourney.infrastructure.persistence.jpa;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;

import com.journey.airlinejourney.domain.journeyevent.BookingCreated;
import com.journey.airlinejourney.domain.journeyevent.CheckoutAbandoned;
import com.journey.airlinejourney.domain.journeyevent.FlightSearched;
import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;
import com.journey.airlinejourney.domain.journeyevent.OfferContext;
import com.journey.airlinejourney.domain.journeyevent.OfferViewed;
import com.journey.airlinejourney.domain.journeyevent.PaymentFailed;
import com.journey.airlinejourney.domain.journeyevent.ProductAddedToBasket;
import com.journey.airlinejourney.domain.journeyevent.ProductContext;
import com.journey.airlinejourney.domain.journeyevent.ProductRemovedFromBasket;
import com.journey.airlinejourney.domain.journeyevent.ProductType;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.json.JsonMapper;

/**
 * Pure round-trip test for the JSONB event payload (design decision D1): every sealed
 * {@link JourneyEvent} subtype must serialize and rehydrate back into an equal object so that
 * derivation logic sees the same context after a restart. Runs without a database.
 */
class JourneyEventJsonMapperTest {

	private final JourneyEventJsonMapper mapper = new JourneyEventJsonMapper(JsonMapper.builder().build());

	private static final Instant WHEN = Instant.parse("2026-07-20T10:15:30Z");

	private void assertRoundTrips(JourneyEvent event) {
		String json = mapper.toJson(event);
		JourneyEvent restored = mapper.fromJson(event.getType(), json);
		assertEquals(event, restored, () -> "round-trip mismatch for " + event.getType() + ": " + json);
	}

	@Test
	void flightSearchedRoundTrips() {
		assertRoundTrips(new FlightSearched("J1", "P1", "SAW", "AMS", LocalDate.of(2026, 8, 1), WHEN));
	}

	@Test
	void offerViewedRoundTripsIncludingOptionalOfferFields() {
		OfferContext offer = new OfferContext("OF1", Optional.of("FLEX"), Optional.of("ECONOMY"),
				new BigDecimal("199.99"), "EUR");
		assertRoundTrips(new OfferViewed("J1", "P1", offer, WHEN));
	}

	@Test
	void offerViewedRoundTripsWithEmptyOptionalFields() {
		OfferContext offer = new OfferContext("OF1", Optional.empty(), Optional.empty(),
				new BigDecimal("50.00"), "USD");
		assertRoundTrips(new OfferViewed("J1", "P1", offer, WHEN));
	}

	@Test
	void productAddedToBasketRoundTrips() {
		ProductContext product = new ProductContext("PR1", ProductType.SEAT, "12A", new BigDecimal("25.00"), "EUR");
		assertRoundTrips(new ProductAddedToBasket("J1", "P1", product, WHEN));
	}

	@Test
	void productRemovedFromBasketRoundTrips() {
		ProductContext product = new ProductContext("PR1", ProductType.BAG, "23kg", new BigDecimal("40.00"), "EUR");
		assertRoundTrips(new ProductRemovedFromBasket("J1", "P1", product, WHEN));
	}

	@Test
	void paymentFailedRoundTrips() {
		assertRoundTrips(new PaymentFailed("J1", "P1", "CARD_DECLINED", WHEN));
	}

	@Test
	void checkoutAbandonedRoundTrips() {
		assertRoundTrips(new CheckoutAbandoned("J1", "P1", "TIMEOUT", WHEN));
	}

	@Test
	void bookingCreatedRoundTrips() {
		assertRoundTrips(new BookingCreated("J1", "P1", "PNR123", WHEN));
	}
}
