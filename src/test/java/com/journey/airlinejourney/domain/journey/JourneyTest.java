package com.journey.airlinejourney.domain.journey;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;

import org.junit.jupiter.api.Test;

import com.journey.airlinejourney.domain.journeyevent.ChannelContext;
import com.journey.airlinejourney.domain.journeyevent.FlightContext;
import com.journey.airlinejourney.domain.journeyevent.FlightSearched;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventType;
import com.journey.airlinejourney.domain.journeyevent.ProductContext;
import com.journey.airlinejourney.domain.journeyevent.ProductType;
import com.journey.airlinejourney.domain.journeyevent.SalesChannel;
import com.journey.airlinejourney.domain.journeystate.BasketStatus;
import com.journey.airlinejourney.domain.journeystate.BookingStatus;
import com.journey.airlinejourney.domain.journeystate.PaymentStatus;

class JourneyTest {

	@Test
	void createPendingCreatesInitialSearchJourney() {
		Instant occurredAt = Instant.parse("2026-07-05T09:00:00Z");

		Journey journey = Journey.createPending("J1", "P1", occurredAt);

		assertEquals("J1", journey.getJourneyId());
		assertEquals("P1", journey.getPassengerId());
		assertEquals(occurredAt, journey.getStartedAt());
		assertEquals(JourneyStage.SEARCHING, journey.getCurrentStage());
		assertEquals(BasketStatus.EMPTY, journey.getBasketStatus());
		assertEquals(PaymentStatus.NOT_STARTED, journey.getPaymentStatus());
		assertEquals(BookingStatus.NOT_BOOKED, journey.getBookingStatus());
		assertFalse(journey.getFlightContext().isPresent());
		assertFalse(journey.getChannelContext().isPresent());
		assertFalse(journey.getLastProductContext().isPresent());
	}

	@Test
	void startFromSearchCreatesJourneyWithFlightAndChannelContext() {
		Instant occurredAt = Instant.parse("2026-07-05T09:00:00Z");
		FlightContext flightContext = new FlightContext("TK123", "IST", "LHR",
				LocalDate.parse("2026-08-01"));
		ChannelContext channelContext = new ChannelContext(SalesChannel.MOBILE);
		FlightSearched event = new FlightSearched("J1", "P1", flightContext, channelContext,
				occurredAt, "evt_001", 1);

		Journey journey = Journey.startFromSearch(event);

		assertEquals(JourneyStage.SEARCHING, journey.getCurrentStage());
		assertEquals(BasketStatus.EMPTY, journey.getBasketStatus());
		assertEquals(PaymentStatus.NOT_STARTED, journey.getPaymentStatus());
		assertEquals(BookingStatus.NOT_BOOKED, journey.getBookingStatus());
		assertEquals(flightContext, journey.getFlightContext().orElseThrow());
		assertEquals(channelContext, journey.getChannelContext().orElseThrow());
		assertEquals(occurredAt, journey.getStartedAt());
		assertEquals(occurredAt, journey.getUpdatedAt());
	}

	@Test
	void rehydrateRestoresAllFields() {
		Instant startedAt = Instant.parse("2026-07-05T09:00:00Z");
		Instant lastEventTime = Instant.parse("2026-07-05T10:00:00Z");
		Instant updatedAt = Instant.parse("2026-07-05T10:01:00Z");
		FlightContext flightContext = new FlightContext("TK123", "IST", "LHR",
				LocalDate.parse("2026-08-01"));
		ChannelContext channelContext = new ChannelContext(SalesChannel.WEB);
		ProductContext productContext = new ProductContext("seat-12A", ProductType.SEAT, "12A",
				BigDecimal.valueOf(19.99), "EUR");

		Journey journey = Journey.rehydrate(
				"J1",
				"P1",
				flightContext,
				channelContext,
				productContext,
				startedAt,
				JourneyStage.PAYMENT_ISSUE,
				BasketStatus.HAS_ITEMS,
				PaymentStatus.FAILED,
				BookingStatus.NOT_BOOKED,
				JourneyEventType.PAYMENT_FAILED,
				lastEventTime,
				updatedAt);

		assertEquals("J1", journey.getJourneyId());
		assertEquals("P1", journey.getPassengerId());
		assertEquals(flightContext, journey.getFlightContext().orElseThrow());
		assertEquals(channelContext, journey.getChannelContext().orElseThrow());
		assertEquals(productContext, journey.getLastProductContext().orElseThrow());
		assertEquals(startedAt, journey.getStartedAt());
		assertEquals(JourneyStage.PAYMENT_ISSUE, journey.getCurrentStage());
		assertEquals(BasketStatus.HAS_ITEMS, journey.getBasketStatus());
		assertEquals(PaymentStatus.FAILED, journey.getPaymentStatus());
		assertEquals(BookingStatus.NOT_BOOKED, journey.getBookingStatus());
		assertEquals(JourneyEventType.PAYMENT_FAILED, journey.getLastEventType());
		assertEquals(lastEventTime, journey.getLastEventTime());
		assertEquals(updatedAt, journey.getUpdatedAt());
	}

	@Test
	void cannotBeConstructedDirectlyFromOutsideClass() {
		boolean hasPublicConstructor = Arrays.stream(Journey.class.getDeclaredConstructors())
				.anyMatch(constructor -> Modifier.isPublic(constructor.getModifiers()));

		assertFalse(hasPublicConstructor);
		assertTrue(Arrays.stream(Journey.class.getDeclaredConstructors())
				.allMatch(constructor -> Modifier.isPrivate(constructor.getModifiers())));
	}
}
