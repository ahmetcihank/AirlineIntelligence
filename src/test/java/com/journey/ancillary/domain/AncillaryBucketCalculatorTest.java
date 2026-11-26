package com.journey.ancillary.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.journey.airlinejourney.domain.journeyevent.BookingCreated;
import com.journey.airlinejourney.domain.journeyevent.ChannelContext;
import com.journey.airlinejourney.domain.journeyevent.FlightContext;
import com.journey.airlinejourney.domain.journeyevent.FlightSearched;
import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;
import com.journey.airlinejourney.domain.journeyevent.ProductAddedToBasket;
import com.journey.airlinejourney.domain.journeyevent.ProductContext;
import com.journey.airlinejourney.domain.journeyevent.ProductRemovedFromBasket;
import com.journey.airlinejourney.domain.journeyevent.ProductType;
import com.journey.airlinejourney.domain.journeyevent.SalesChannel;

import org.junit.jupiter.api.Test;

/**
 * Behaviour of the reference implementation, one rule per test.
 *
 * <p>These are the cases the materialized view has to agree with. {@code
 * AncillaryBucketViewParityTest} runs the same shapes through PostgreSQL; when a rule changes,
 * both the SQL and this file move together.
 */
class AncillaryBucketCalculatorTest {

	private static final LocalDate DEPARTURE = LocalDate.of(2026, 8, 15);
	private static final Instant DAY = Instant.parse("2026-08-10T10:00:00Z");
	private static final int DTD = 5;

	private final AncillaryBucketCalculator calculator = new AncillaryBucketCalculator();

	@Test
	void countsOneAttachPerBookingButEveryUnit() {
		// Two separate bags on one booking: one passenger attached, two units sold.
		List<JourneyEvent> events = new ArrayList<>(List.of(
				search("J1", DAY),
				add("J1", "bag-1", ProductType.BAG, "45.00", DAY.plusSeconds(60)),
				add("J1", "bag-2", ProductType.BAG, "45.00", DAY.plusSeconds(90)),
				booking("J1", DAY.plusSeconds(120))));

		AncillaryBucket bag = bucketFor(calculator.calculate(events), ProductType.BAG);

		assertEquals(1, bag.bookings());
		assertEquals(1, bag.attachedBookings(), "two bags on one booking is still one attach");
		assertEquals(2, bag.attachedUnits());
		assertEquals(2, bag.basketAdds());
		assertEquals(Optional.of(new BigDecimal("1.0000")), bag.attachRate());
	}

	@Test
	void doesNotCountAProductThatWasAddedAndThenRemoved() {
		List<JourneyEvent> events = new ArrayList<>(List.of(
				search("J1", DAY),
				add("J1", "bag-1", ProductType.BAG, "45.00", DAY.plusSeconds(60)),
				remove("J1", "bag-1", ProductType.BAG, "45.00", DAY.plusSeconds(90)),
				booking("J1", DAY.plusSeconds(120))));

		AncillaryBucket bag = bucketFor(calculator.calculate(events), ProductType.BAG);

		assertEquals(1, bag.bookings());
		assertEquals(0, bag.attachedBookings(), "a net-zero basket is not an attach");
		assertEquals(0, bag.attachedUnits());
		assertEquals(1, bag.basketAdds(), "the add still happened and is still counted");
		assertEquals(1, bag.basketRemoves());
		assertEquals(Optional.of(new BigDecimal("0.0000")), bag.attachRate(),
				"a measured zero, not an absent rate");
	}

	@Test
	void ignoresProductsAddedAfterTheBooking() {
		List<JourneyEvent> events = new ArrayList<>(List.of(
				search("J1", DAY),
				booking("J1", DAY.plusSeconds(60)),
				add("J1", "bag-1", ProductType.BAG, "45.00", DAY.plusSeconds(120))));

		AncillaryBucket bag = bucketFor(calculator.calculate(events), ProductType.BAG);

		assertEquals(1, bag.bookings());
		assertEquals(0, bag.attachedBookings(), "post-booking ancillary is a separate metric");
		assertEquals(1, bag.basketAdds(), "the add event itself is still visible");
	}

	@Test
	void countsSearchesForJourneysThatNeverBooked() {
		List<JourneyEvent> events = new ArrayList<>(List.of(search("J1", DAY)));

		AncillaryBucket bag = bucketFor(calculator.calculate(events), ProductType.BAG);

		assertEquals(1, bag.searches());
		assertEquals(0, bag.bookings());
		assertTrue(bag.attachRate().isEmpty(), "no bookings means no rate, not a rate of zero");
	}

	@Test
	void creditsTheBookedFlightWhenAJourneySearchedSeveralRoutes() {
		FlightContext other = new FlightContext("TK9999", "LHR", "AMS", DEPARTURE);
		List<JourneyEvent> events = new ArrayList<>(List.of(
				new FlightSearched("J1", "P1", other, channel(), DAY, "e1", 1),
				search("J1", DAY.plusSeconds(30)),
				add("J1", "bag-1", ProductType.BAG, "45.00", DAY.plusSeconds(60)),
				booking("J1", DAY.plusSeconds(120))));

		List<AncillaryBucket> buckets = calculator.calculate(events);

		AncillaryBucket booked = bucketFor(buckets, ProductType.BAG);
		assertEquals(1, booked.bookings());
		assertEquals(1, booked.attachedBookings());

		// The abandoned route keeps its search but gains no booking and no basket activity.
		AncillaryBucket abandoned = buckets.stream()
				.filter(b -> b.route().equals("LHR-AMS") && b.productType() == ProductType.BAG)
				.findFirst().orElseThrow();
		assertEquals(1, abandoned.searches());
		assertEquals(0, abandoned.bookings());
		assertEquals(0, abandoned.basketAdds(), "basket activity follows the booked flight");
	}

	@Test
	void countsAReplayedEventOnlyOnce() {
		ProductContext bag = new ProductContext("bag-1", ProductType.BAG, "Checked bag", new BigDecimal("45.00"), "EUR");
		JourneyEvent duplicated = new ProductAddedToBasket("J1", "P1", bag, flight(), channel(),
				DAY.plusSeconds(60), "evt-dup", 1);

		List<JourneyEvent> events = new ArrayList<>(List.of(
				search("J1", DAY),
				duplicated,
				new ProductAddedToBasket("J1", "P1", bag, flight(), channel(), DAY.plusSeconds(60), "evt-dup", 1),
				booking("J1", DAY.plusSeconds(120))));

		AncillaryBucket result = bucketFor(calculator.calculate(events), ProductType.BAG);

		assertEquals(1, result.basketAdds(), "the same event_id twice is one event");
		assertEquals(1, result.attachedUnits());
	}

	@Test
	void reportsEveryProductTypeSoAnAbsentOneReadsAsZero() {
		List<JourneyEvent> events = new ArrayList<>(List.of(
				search("J1", DAY),
				add("J1", "bag-1", ProductType.BAG, "45.00", DAY.plusSeconds(60)),
				booking("J1", DAY.plusSeconds(120))));

		List<AncillaryBucket> buckets = calculator.calculate(events);

		for (ProductType productType : ProductType.values()) {
			AncillaryBucket bucket = bucketFor(buckets, productType);
			assertEquals(1, bucket.bookings(), "every product row carries the grain's booking count");
		}
		assertEquals(0, bucketFor(buckets, ProductType.SEAT).attachedBookings());
	}

	@Test
	void averagesTheDisplayedPriceAcrossAddsOnly() {
		List<JourneyEvent> events = new ArrayList<>(List.of(
				search("J1", DAY),
				add("J1", "seat-1", ProductType.SEAT, "12.00", DAY.plusSeconds(60)),
				add("J1", "seat-2", ProductType.SEAT, "25.00", DAY.plusSeconds(70)),
				booking("J1", DAY.plusSeconds(120))));

		AncillaryBucket seat = bucketFor(calculator.calculate(events), ProductType.SEAT);

		assertEquals(new BigDecimal("18.50"), seat.avgPrice());
		assertEquals("EUR", seat.currency());
	}

	@Test
	void bandsTheRawDaysToDeparture() {
		AncillaryBucket bucket = bucketFor(calculator.calculate(List.of(
				search("J1", DAY), booking("J1", DAY.plusSeconds(60)))), ProductType.BAG);

		assertEquals(DTD, bucket.dtd());
		assertEquals(DtdBand.FOUR_SEVEN, bucket.dtdBand());
		assertEquals("4-7", bucket.dtdBand().label());
		assertFalse(bucket.route().isBlank());
	}

	// --- helpers ------------------------------------------------------------------------------

	private AncillaryBucket bucketFor(List<AncillaryBucket> buckets, ProductType productType) {
		return buckets.stream()
				.filter(b -> b.route().equals("IST-LHR") && b.dtd() == DTD && b.productType() == productType)
				.findFirst()
				.orElseThrow(() -> new AssertionError("no IST-LHR bucket at DTD " + DTD + " for " + productType));
	}

	private FlightContext flight() {
		return new FlightContext("TK1001", "IST", "LHR", DEPARTURE);
	}

	private ChannelContext channel() {
		return new ChannelContext(SalesChannel.WEB);
	}

	private JourneyEvent search(String journeyId, Instant at) {
		return new FlightSearched(journeyId, "P1", flight(), channel(), at, "evt-s-" + journeyId + "-" + at, 1);
	}

	private JourneyEvent booking(String journeyId, Instant at) {
		return new BookingCreated(journeyId, "P1", "BKG-" + journeyId, flight(), channel(), at,
				"evt-b-" + journeyId + "-" + at, 1);
	}

	private JourneyEvent add(String journeyId, String productId, ProductType type, String price, Instant at) {
		return new ProductAddedToBasket(journeyId, "P1", product(productId, type, price), flight(), channel(), at,
				"evt-a-" + journeyId + "-" + productId + "-" + at, 1);
	}

	private JourneyEvent remove(String journeyId, String productId, ProductType type, String price, Instant at) {
		return new ProductRemovedFromBasket(journeyId, "P1", product(productId, type, price), flight(), channel(), at,
				"evt-r-" + journeyId + "-" + productId + "-" + at, 1);
	}

	private ProductContext product(String productId, ProductType type, String price) {
		return new ProductContext(productId, type, type.name(), new BigDecimal(price), "EUR");
	}
}
