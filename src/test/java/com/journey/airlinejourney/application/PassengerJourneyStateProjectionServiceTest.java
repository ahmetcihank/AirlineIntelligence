package com.journey.airlinejourney.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.journey.airlinejourney.domain.journey.Journey;
import com.journey.airlinejourney.domain.journey.JourneyStage;
import com.journey.airlinejourney.domain.journeyevent.BookingCreated;
import com.journey.airlinejourney.domain.journeyevent.CheckoutAbandoned;
import com.journey.airlinejourney.domain.journeyevent.FlightSearched;
import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventType;
import com.journey.airlinejourney.domain.journeyevent.OfferContext;
import com.journey.airlinejourney.domain.journeyevent.OfferViewed;
import com.journey.airlinejourney.domain.journeyevent.PaymentFailed;
import com.journey.airlinejourney.domain.journeyevent.ProductAddedToBasket;
import com.journey.airlinejourney.domain.journeyevent.ProductContext;
import com.journey.airlinejourney.domain.journeyevent.ProductRemovedFromBasket;
import com.journey.airlinejourney.domain.journeyevent.ProductType;
import com.journey.airlinejourney.application.PassengerJourneyState;
import com.journey.airlinejourney.application.PassengerJourneyStateProjectionService;
import com.journey.airlinejourney.domain.journeystate.BasketStatus;
import com.journey.airlinejourney.domain.journeystate.BookingStatus;
import com.journey.airlinejourney.domain.journeystate.PaymentStatus;
import com.journey.airlinejourney.infrastructure.persistence.InMemoryPassengerJourneyStateRepository;

class PassengerJourneyStateProjectionServiceTest {

	private InMemoryPassengerJourneyStateRepository repository;
	private PassengerJourneyStateProjectionService projectionService;
	private Journey journey;

	@BeforeEach
	void setUp() {
		repository = new InMemoryPassengerJourneyStateRepository();
		projectionService = new PassengerJourneyStateProjectionService(repository);
		journey = Journey.createPending("J1", "P1", Instant.parse("2026-07-04T09:00:00Z"));
	}

	@Test
	void createsStateWhenMissingAndProjectsFlightSearched() {
		Instant eventTime = Instant.parse("2026-07-04T10:00:00Z");
		FlightSearched event = new FlightSearched("J1", "P1", "IST", "LHR",
				LocalDate.parse("2026-08-01"), eventTime);

		journey.apply(event);
		PassengerJourneyState state = projectionService.projectFrom(journey);

		assertEquals("P1", state.getPassengerId());
		assertEquals("J1", state.getJourneyId());
		assertEquals(JourneyStage.SEARCHING, state.getCurrentStage());
		assertEquals(BasketStatus.EMPTY, state.getBasketStatus());
		assertEquals(PaymentStatus.NOT_STARTED, state.getPaymentStatus());
		assertEquals(BookingStatus.NOT_BOOKED, state.getBookingStatus());
		assertEquals(JourneyEventType.FLIGHT_SEARCHED, state.getLastEventType());
		assertEquals(eventTime, state.getLastEventTime());
		assertEquals(eventTime, state.getUpdatedAt());
		assertTrue(repository.findByJourneyId("J1").isPresent());
	}

	@Test
	void projectsOfferViewed() {
		Instant eventTime = Instant.parse("2026-07-04T10:05:00Z");

		journey.apply(new OfferViewed("J1", "P1", offer(), eventTime));
		PassengerJourneyState state = projectionService.projectFrom(journey);

		assertEquals(JourneyStage.EVALUATING_OFFER, state.getCurrentStage());
		assertEquals(JourneyEventType.OFFER_VIEWED, state.getLastEventType());
		assertEquals(eventTime, state.getLastEventTime());
	}

	@Test
	void projectsProductAddedToBasket() {
		Instant eventTime = Instant.parse("2026-07-04T10:10:00Z");

		journey.apply(new ProductAddedToBasket("J1", "P1", product(), eventTime));
		PassengerJourneyState state = projectionService.projectFrom(journey);

		assertEquals(JourneyStage.BUILDING_BASKET, state.getCurrentStage());
		assertEquals(BasketStatus.HAS_ITEMS, state.getBasketStatus());
		assertEquals(JourneyEventType.PRODUCT_ADDED_TO_BASKET, state.getLastEventType());
		assertEquals(eventTime, state.getUpdatedAt());
	}

	@Test
	void projectsProductRemovedFromBasketWithoutPriceSensitivityInterpretation() {
		journey.apply(new ProductAddedToBasket("J1", "P1", product(),
				Instant.parse("2026-07-04T10:10:00Z")));

		journey.apply(new ProductRemovedFromBasket("J1", "P1", product(),
				Instant.parse("2026-07-04T10:12:00Z")));
		PassengerJourneyState state = projectionService.projectFrom(journey);

		assertEquals(JourneyStage.BUILDING_BASKET, state.getCurrentStage());
		assertEquals(BasketStatus.UPDATED, state.getBasketStatus());
		assertEquals(JourneyEventType.PRODUCT_REMOVED_FROM_BASKET, state.getLastEventType());
	}

	@Test
	void projectsPaymentFailed() {
		Instant eventTime = Instant.parse("2026-07-04T10:15:00Z");

		journey.apply(new PaymentFailed("J1", "P1", "CARD_DECLINED", eventTime));
		PassengerJourneyState state = projectionService.projectFrom(journey);

		assertEquals(JourneyStage.PAYMENT_ISSUE, state.getCurrentStage());
		assertEquals(PaymentStatus.FAILED, state.getPaymentStatus());
		assertEquals(JourneyEventType.PAYMENT_FAILED, state.getLastEventType());
	}

	@Test
	void projectsCheckoutAbandoned() {
		Instant eventTime = Instant.parse("2026-07-04T10:20:00Z");

		journey.apply(new CheckoutAbandoned("J1", "P1", "Passenger left checkout", eventTime));
		PassengerJourneyState state = projectionService.projectFrom(journey);

		assertEquals(JourneyStage.ABANDONED, state.getCurrentStage());
		assertEquals(BasketStatus.ABANDONED, state.getBasketStatus());
		assertEquals(JourneyEventType.CHECKOUT_ABANDONED, state.getLastEventType());
	}

	@Test
	void projectsBookingCreated() {
		Instant eventTime = Instant.parse("2026-07-04T10:25:00Z");

		journey.apply(new BookingCreated("J1", "P1", "PNR123", eventTime));
		PassengerJourneyState state = projectionService.projectFrom(journey);

		assertEquals(JourneyStage.BOOKED, state.getCurrentStage());
		assertEquals(BookingStatus.BOOKED, state.getBookingStatus());
		assertEquals(JourneyEventType.BOOKING_CREATED, state.getLastEventType());
	}

	@Test
	void projectsFromJourneyAndSavesToRepository() {
		journey.apply(new PaymentFailed("J1", "P1",
				"CARD_DECLINED", Instant.parse("2026-07-04T10:15:00Z")));

		PassengerJourneyState projected = projectionService.projectFrom(journey);

		assertEquals("P1", projected.getPassengerId());
		assertEquals("J1", projected.getJourneyId());
		assertEquals(JourneyStage.PAYMENT_ISSUE, projected.getCurrentStage());
		assertNotNull(repository.findByJourneyId("J1").orElseThrow());
	}

	private OfferContext offer() {
		return new OfferContext("OFFER-1", Optional.of("FLEX"), Optional.of("ECONOMY"), BigDecimal.valueOf(320),
				"EUR");
	}

	private ProductContext product() {
		return new ProductContext("BAG-23KG", ProductType.BAG, "23KG BAG", BigDecimal.valueOf(45), "EUR");
	}
}
