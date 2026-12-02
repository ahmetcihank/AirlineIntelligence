package com.journey.ancillary.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import com.journey.airlinejourney.domain.journeyevent.AncillaryOfferShown;
import com.journey.airlinejourney.domain.journeyevent.BookingCreated;
import com.journey.airlinejourney.domain.journeyevent.ChannelContext;
import com.journey.airlinejourney.domain.journeyevent.FlightContext;
import com.journey.airlinejourney.domain.journeyevent.FlightSearched;
import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;
import com.journey.airlinejourney.domain.journeyevent.OfferContext;
import com.journey.airlinejourney.domain.journeyevent.OfferPlacement;
import com.journey.airlinejourney.domain.journeyevent.OfferViewed;
import com.journey.airlinejourney.domain.journeyevent.PaymentFailed;
import com.journey.airlinejourney.domain.journeyevent.ProductAddedToBasket;
import com.journey.airlinejourney.domain.journeyevent.ProductContext;
import com.journey.airlinejourney.domain.journeyevent.ProductRemovedFromBasket;
import com.journey.airlinejourney.domain.journeyevent.ProductType;
import com.journey.airlinejourney.domain.journeyevent.SalesChannel;

import org.junit.jupiter.api.Test;

/**
 * The classification rules, one scenario per outcome plus the orderings that decide between them.
 *
 * <p>The order of the rules is the product definition, not an implementation detail: it is what
 * decides whether a passenger who both had the bag in their fare and bought another one counts as
 * a buyer. These tests exist mainly to pin that order down.
 */
class JourneyOutcomeClassifierTest {

	private static final LocalDate DEPARTURE = LocalDate.of(2026, 8, 15);
	private static final FlightContext FLIGHT = new FlightContext("TK1001", "IST", "LHR", DEPARTURE);
	private static final Instant TRACKING_SINCE = Instant.parse("2026-06-16T00:00:00Z");
	private static final Instant DEFAULT_START = Instant.parse("2026-08-10T10:00:00Z");
	private static final Instant BEFORE_TRACKING = Instant.parse("2026-06-01T09:00:00Z");

	private final JourneyOutcomeClassifier classifier = new JourneyOutcomeClassifier();

	@Test
	void aBagCarriedToCheckoutIsBought() {
		Journey journey = journey().offerShown(ProductType.BAG).add(ProductType.BAG).book();

		assertEquals(AncillaryOutcome.BOUGHT, outcome(journey, ProductType.BAG));
	}

	@Test
	void aFareThatIncludesTheBagIsNotAMissedSale() {
		Journey journey = journey().fare("FLEX").book();

		assertEquals(AncillaryOutcome.INCLUDED_IN_FARE, outcome(journey, ProductType.BAG, flexIncludesBag()));
	}

	@Test
	void buyingOutranksHavingItIncluded() {
		// Both labels fit; the first one in the rule order wins, and someone who paid for a second
		// bag is a buyer however generous their fare was.
		Journey journey = journey().fare("FLEX").offerShown(ProductType.BAG).add(ProductType.BAG).book();

		assertEquals(AncillaryOutcome.BOUGHT, outcome(journey, ProductType.BAG, flexIncludesBag()));
	}

	@Test
	void aBagDroppedBetweenAddAndRemoveWithAFailedPaymentIsBlamedOnThePayment() {
		Journey journey = journey().offerShown(ProductType.BAG).add(ProductType.BAG)
				.paymentFailed().remove(ProductType.BAG).book();

		assertEquals(AncillaryOutcome.REMOVED_AFTER_PAY_FAIL, outcome(journey, ProductType.BAG));
	}

	@Test
	void aPaymentFailureOutsideTheWindowDoesNotGetTheBlame() {
		// The payment failed before the bag was ever in the basket, so dropping it later was a
		// decision about the bag, not a casualty of the checkout.
		Journey journey = journey().paymentFailed().offerShown(ProductType.BAG)
				.add(ProductType.BAG).remove(ProductType.BAG).book();

		assertEquals(AncillaryOutcome.ADDED_REMOVED, outcome(journey, ProductType.BAG));
	}

	@Test
	void addingRemovingAndAddingAgainEndsUpBought() {
		Journey journey = journey().offerShown(ProductType.BAG)
				.add(ProductType.BAG).remove(ProductType.BAG).add(ProductType.BAG).book();

		assertEquals(AncillaryOutcome.BOUGHT, outcome(journey, ProductType.BAG));
	}

	@Test
	void keepingOneBagAndDroppingAnotherStillCountsAsBought() {
		// Decided per product, not on the type's net total, which is also how the bucket counts an
		// attached booking; the two must not disagree.
		Journey journey = journey()
				.offerShown(ProductType.BAG)
				.add(ProductType.BAG, "bag-1").add(ProductType.BAG, "bag-2")
				.remove(ProductType.BAG, "bag-1")
				.book();

		assertEquals(AncillaryOutcome.BOUGHT, outcome(journey, ProductType.BAG));
	}

	@Test
	void anOfferSeenAndIgnoredIsNotTheSameAsNeverSeeingOne() {
		assertEquals(AncillaryOutcome.SHOWN_NOT_ADDED,
				outcome(journey().offerShown(ProductType.BAG).book(), ProductType.BAG));
		assertEquals(AncillaryOutcome.NOT_SHOWN,
				outcome(journey().book(), ProductType.BAG));
	}

	@Test
	void aBookingFromBeforeTrackingIsUntrackedRatherThanUnseen() {
		Journey journey = journeyStartingAt(BEFORE_TRACKING).book();

		assertEquals(AncillaryOutcome.UNTRACKED, outcome(journey, ProductType.BAG),
				"a gap cannot be blamed on visibility that was not being measured yet");
	}

	@Test
	void anOfferRecordedBeforeTrackingStillCountsAsSeen() {
		// Evidence beats a date: if the event is there, the offer demonstrably was shown.
		Journey journey = journeyStartingAt(BEFORE_TRACKING).offerShown(ProductType.BAG).book();

		assertEquals(AncillaryOutcome.SHOWN_NOT_ADDED, outcome(journey, ProductType.BAG));
	}

	@Test
	void aJourneyThatNeverBookedHasNoOutcomeAtAll() {
		List<JourneyEvent> events = List.of(
				new FlightSearched("J1", "P1", FLIGHT, web(), DEFAULT_START, "evt-1", 1),
				new ProductAddedToBasket("J1", "P1", product(ProductType.BAG, "bag-1"), FLIGHT, web(),
						DEFAULT_START.plusSeconds(60), "evt-2", 1));

		assertTrue(classifier.classify(events, FareFamilyCatalog.empty(), TRACKING_SINCE).isEmpty(),
				"not buying a bag is not a finding when the passenger did not buy a ticket either");
	}

	@Test
	void anythingBoughtAfterTheBookingBelongsToADifferentQuestion() {
		Journey journey = journey().book().addAfterBooking(ProductType.BAG);

		assertEquals(AncillaryOutcome.NOT_SHOWN, outcome(journey, ProductType.BAG),
				"post-booking ancillary sales are their own metric, not evidence about this checkout");
	}

	@Test
	void everyProductTypeIsClassified() {
		Map<ProductType, AncillaryOutcome> outcomes =
				classifier.classify(journey().book().events(), FareFamilyCatalog.empty(), TRACKING_SINCE);

		assertEquals(Set.of(ProductType.values()), outcomes.keySet(),
				"a product type with no row would leave a hole in the bucket's counters");
	}

	@Test
	void theBookedFareOutranksABrowsedOne() {
		// Browsed FLEX, booked BASIC: the bag was never included, so this is a real missed sale.
		Journey journey = journey().fare("FLEX").bookOnFare("BASIC");

		assertEquals(AncillaryOutcome.NOT_SHOWN, outcome(journey, ProductType.BAG, flexIncludesBag()));
	}

	// --- Fixture ----------------------------------------------------------------------------------

	private AncillaryOutcome outcome(Journey journey, ProductType productType) {
		return outcome(journey, productType, FareFamilyCatalog.empty());
	}

	private AncillaryOutcome outcome(Journey journey, ProductType productType, FareFamilyCatalog catalog) {
		return classifier.classify(journey.events(), catalog, TRACKING_SINCE).get(productType);
	}

	private FareFamilyCatalog flexIncludesBag() {
		return new FareFamilyCatalog() {

			@Override
			public boolean includes(String fareFamily, ProductType productType) {
				return "FLEX".equals(fareFamily) && productType == ProductType.BAG;
			}

			@Override
			public boolean isEmpty() {
				return false;
			}
		};
	}

	private Journey journey() {
		return new Journey(DEFAULT_START);
	}

	private Journey journeyStartingAt(Instant start) {
		return new Journey(start);
	}

	private static ChannelContext web() {
		return new ChannelContext(SalesChannel.WEB);
	}

	private static ProductContext product(ProductType type, String productId) {
		return new ProductContext(productId, type, type.name(), new BigDecimal("45.00"), "EUR");
	}

	/** Builds one journey's event list in the order the steps are written. */
	private static final class Journey {

		private final List<JourneyEvent> events = new ArrayList<>();
		private final Instant start;
		private String fareFamily;
		private int step;

		Journey(Instant start) {
			this.start = start;
		}

		private Instant at(int offset) {
			return start.plusSeconds(offset * 60L);
		}

		Journey fare(String fareFamily) {
			this.fareFamily = fareFamily;
			events.add(new OfferViewed("J1", "P1", offer(fareFamily), FLIGHT, web(), at(step++),
					"evt-" + step, 1));
			return this;
		}

		Journey offerShown(ProductType type) {
			events.add(new AncillaryOfferShown("J1", "P1", product(type, type.name().toLowerCase() + "-1"),
					OfferPlacement.CHECKOUT, FLIGHT, web(), at(step++), "evt-" + step, 1));
			return this;
		}

		Journey add(ProductType type) {
			return add(type, type.name().toLowerCase() + "-1");
		}

		Journey add(ProductType type, String productId) {
			events.add(new ProductAddedToBasket("J1", "P1", product(type, productId), FLIGHT, web(),
					at(step++), "evt-" + step, 1));
			return this;
		}

		Journey remove(ProductType type, String productId) {
			events.add(new ProductRemovedFromBasket("J1", "P1", product(type, productId), FLIGHT, web(),
					at(step++), "evt-" + step, 1));
			return this;
		}

		Journey remove(ProductType type) {
			return remove(type, type.name().toLowerCase() + "-1");
		}

		Journey paymentFailed() {
			events.add(new PaymentFailed("J1", "P1", "CARD_DECLINED", FLIGHT, web(), at(step++),
					"evt-" + step, 1));
			return this;
		}

		Journey book() {
			return bookOnFare(fareFamily);
		}

		Journey bookOnFare(String bookedFare) {
			events.add(new BookingCreated("J1", "P1", "BKG-1", offer(bookedFare), FLIGHT, web(),
					at(step++), "evt-" + step, 1));
			return this;
		}

		Journey addAfterBooking(ProductType type) {
			events.add(new ProductAddedToBasket("J1", "P1", product(type, type.name().toLowerCase() + "-1"),
					FLIGHT, web(), at(step + 10), "evt-post", 1));
			return this;
		}

		List<JourneyEvent> events() {
			return List.copyOf(events);
		}

		private static OfferContext offer(String fareFamily) {
			return new OfferContext("offer-1", Optional.ofNullable(fareFamily), Optional.of("ECONOMY"),
					new BigDecimal("199.99"), "EUR");
		}
	}
}
