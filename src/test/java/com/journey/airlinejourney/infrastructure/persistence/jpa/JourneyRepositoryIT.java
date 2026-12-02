package com.journey.airlinejourney.infrastructure.persistence.jpa;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import com.journey.airlinejourney.domain.journey.Journey;
import com.journey.airlinejourney.domain.journey.JourneyRepository;
import com.journey.airlinejourney.domain.journey.JourneyStage;
import com.journey.airlinejourney.domain.journeyevent.ChannelContext;
import com.journey.airlinejourney.domain.journeyevent.FlightContext;
import com.journey.airlinejourney.domain.journeyevent.FlightSearched;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventType;
import com.journey.airlinejourney.domain.journeyevent.ProductAddedToBasket;
import com.journey.airlinejourney.domain.journeyevent.ProductContext;
import com.journey.airlinejourney.domain.journeyevent.ProductType;
import com.journey.airlinejourney.domain.journeyevent.SalesChannel;
import com.journey.airlinejourney.domain.journeystate.BasketStatus;
import com.journey.airlinejourney.domain.journeystate.BookingStatus;
import com.journey.airlinejourney.domain.journeystate.PaymentStatus;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class JourneyRepositoryIT extends AbstractPostgresIntegrationTest {

	@Autowired
	private JourneyRepository journeyRepository;

	private static final Instant STARTED = Instant.parse("2026-07-20T09:00:00Z");
	private static final Instant UPDATED = Instant.parse("2026-07-20T09:05:00Z");
	private static final LocalDate DEPARTURE = LocalDate.of(2026, 8, 1);

	@Test
	void savesAndRehydratesFullAggregate() {
		Journey journey = Journey.startFromSearch(
				new FlightSearched("J-REH-1", "P1", "SAW", "AMS", DEPARTURE, STARTED));
		ProductContext product = new ProductContext("PR1", ProductType.SEAT, "12A", new BigDecimal("25.00"), "EUR");
		FlightContext flight = new FlightContext("PC1234", "SAW", "AMS", DEPARTURE);
		journey.apply(new ProductAddedToBasket("J-REH-1", "P1", product, flight,
				new ChannelContext(SalesChannel.WEB), UPDATED, "evt-1", 1));

		journeyRepository.save(journey);

		Journey reloaded = journeyRepository.findByJourneyId("J-REH-1").orElseThrow();
		assertEquals("P1", reloaded.getPassengerId());
		assertEquals(JourneyStage.BUILDING_BASKET, reloaded.getCurrentStage());
		assertEquals(BasketStatus.HAS_ITEMS, reloaded.getBasketStatus());
		assertEquals(PaymentStatus.NOT_STARTED, reloaded.getPaymentStatus());
		assertEquals(BookingStatus.NOT_BOOKED, reloaded.getBookingStatus());
		assertEquals(STARTED, reloaded.getStartedAt());
		assertEquals(UPDATED, reloaded.getUpdatedAt());
		assertEquals(JourneyEventType.PRODUCT_ADDED_TO_BASKET, reloaded.getLastEventType());
		assertEquals(UPDATED, reloaded.getLastEventTime());

		FlightContext reloadedFlight = reloaded.getFlightContext().orElseThrow();
		assertEquals("PC1234", reloadedFlight.flightNumber());
		assertEquals("SAW", reloadedFlight.origin());
		assertEquals("AMS", reloadedFlight.destination());
		assertEquals(DEPARTURE, reloadedFlight.departureDate());

		assertEquals(SalesChannel.WEB, reloaded.getChannelContext().orElseThrow().salesChannel());

		ProductContext reloadedProduct = reloaded.getLastProductContext().orElseThrow();
		assertEquals("PR1", reloadedProduct.productId());
		assertEquals(ProductType.SEAT, reloadedProduct.productType());
		// Compared numerically, not with equals: product_price is NUMERIC(19,4), so a round trip
		// comes back as 25.0000. The value survived; only the column's scale is visible, and
		// asserting on that would be asserting on the DDL rather than on the mapping.
		assertEquals(0, new BigDecimal("25.00").compareTo(reloadedProduct.price()),
				() -> "expected 25.00, got " + reloadedProduct.price());
	}

	@Test
	void preservesAbsentContextsAsEmpty() {
		Journey journey = Journey.start("J-REH-2", "P2", STARTED);

		journeyRepository.save(journey);

		Journey reloaded = journeyRepository.findByJourneyId("J-REH-2").orElseThrow();
		assertTrue(reloaded.getFlightContext().isEmpty());
		assertTrue(reloaded.getChannelContext().isEmpty());
		assertTrue(reloaded.getLastProductContext().isEmpty());
	}

	@Test
	void returnsEmptyForUnknownJourney() {
		assertEquals(Optional.empty(), journeyRepository.findByJourneyId("does-not-exist"));
	}

	@Test
	void listsJourneysMostRecentlyUpdatedFirstWithJourneyIdTieBreaker() {
		// updatedAt equals the last applied event's instant, or startedAt when no event was applied.
		journeyRepository.save(Journey.start("J-LIST-B", "P1", Instant.parse("2026-07-21T10:00:00Z")));
		journeyRepository.save(Journey.start("J-LIST-C", "P2", Instant.parse("2026-07-21T12:00:00Z")));
		journeyRepository.save(Journey.start("J-LIST-A", "P3", Instant.parse("2026-07-21T12:00:00Z")));

		List<String> journeyIds = journeyRepository.findAllOrderedByUpdatedAtDesc().stream()
				.map(Journey::getJourneyId)
				.filter(id -> id.startsWith("J-LIST-"))
				.toList();

		assertEquals(List.of("J-LIST-A", "J-LIST-C", "J-LIST-B"), journeyIds);
	}
}
