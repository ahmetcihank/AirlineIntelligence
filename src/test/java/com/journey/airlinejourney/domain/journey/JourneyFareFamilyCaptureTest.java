package com.journey.airlinejourney.domain.journey;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;

import com.journey.airlinejourney.domain.journeyevent.BookingCreated;
import com.journey.airlinejourney.domain.journeyevent.ChannelContext;
import com.journey.airlinejourney.domain.journeyevent.FlightContext;
import com.journey.airlinejourney.domain.journeyevent.FlightSearched;
import com.journey.airlinejourney.domain.journeyevent.OfferContext;
import com.journey.airlinejourney.domain.journeyevent.OfferViewed;
import com.journey.airlinejourney.domain.journeyevent.SalesChannel;

import org.junit.jupiter.api.Test;

/**
 * Which fare the journey ends up on.
 *
 * <p>It decides whether an ancillary was ever the passenger's to buy, so getting it wrong does not
 * produce an error — it produces leakage that was never there. A passenger who browsed a
 * bag-inclusive fare and booked a basic one has a real missed bag sale; crediting the browsed fare
 * would quietly excuse it.
 */
class JourneyFareFamilyCaptureTest {

	private static final FlightContext FLIGHT =
			new FlightContext("TK1001", "IST", "LHR", LocalDate.of(2026, 8, 15));

	@Test
	void aViewedOfferSetsTheFareFamily() {
		Journey journey = searchingJourney();
		journey.apply(offerViewed("FLEX", at(1)));

		assertEquals(Optional.of("FLEX"), journey.getFareFamily());
		assertEquals(Optional.of("ECONOMY"), journey.getCabin());
	}

	@Test
	void theBookedFareOverridesTheBrowsedOne() {
		Journey journey = searchingJourney();
		journey.apply(offerViewed("FLEX", at(1)));
		journey.apply(booking("BASIC", at(2)));

		assertEquals(Optional.of("BASIC"), journey.getFareFamily(),
				"the fare they paid for is the one that decides what was included");
	}

	@Test
	void browsingAfterBookingDoesNotRewriteWhatWasBought() {
		Journey journey = searchingJourney();
		journey.apply(booking("BASIC", at(1)));
		journey.apply(offerViewed("BUSINESS", at(2)));

		assertEquals(Optional.of("BASIC"), journey.getFareFamily());
	}

	@Test
	void aBookingWithoutOfferDetailsLeavesTheBrowsedFareInPlace() {
		// Producers that predate fare capture send no offer on the booking; the journey keeps the
		// best information it has rather than losing it.
		Journey journey = searchingJourney();
		journey.apply(offerViewed("FLEX", at(1)));
		journey.apply(new BookingCreated("J1", "P1", "BKG-1", FLIGHT, web(), at(2), "evt-3", 1));

		assertEquals(Optional.of("FLEX"), journey.getFareFamily());
	}

	@Test
	void aJourneyWithNoOfferAtAllHasNoFareFamily() {
		assertTrue(searchingJourney().getFareFamily().isEmpty());
	}

	@Test
	void showingAnAncillaryOfferRecordsWhenItHappened() {
		Journey journey = searchingJourney();
		Instant shownAt = at(3);
		journey.apply(new com.journey.airlinejourney.domain.journeyevent.AncillaryOfferShown("J1", "P1",
				new com.journey.airlinejourney.domain.journeyevent.ProductContext("bag-1",
						com.journey.airlinejourney.domain.journeyevent.ProductType.BAG, "Bag",
						new BigDecimal("45.00"), "EUR"),
				com.journey.airlinejourney.domain.journeyevent.OfferPlacement.CHECKOUT,
				FLIGHT, web(), shownAt, "evt-9", 1));

		assertEquals(Optional.of(shownAt), journey.getLastAncillaryOfferAt());
	}

	// --- Fixture ----------------------------------------------------------------------------------

	private Journey searchingJourney() {
		return Journey.startFromSearch(new FlightSearched("J1", "P1", FLIGHT, web(), at(0), "evt-1", 1));
	}

	private OfferViewed offerViewed(String fareFamily, Instant occurredAt) {
		return new OfferViewed("J1", "P1", offer(fareFamily), FLIGHT, web(), occurredAt,
				"evt-" + occurredAt.getEpochSecond(), 1);
	}

	private BookingCreated booking(String fareFamily, Instant occurredAt) {
		return new BookingCreated("J1", "P1", "BKG-1", offer(fareFamily), FLIGHT, web(), occurredAt,
				"evt-b-" + occurredAt.getEpochSecond(), 1);
	}

	private OfferContext offer(String fareFamily) {
		return new OfferContext("offer-1", Optional.of(fareFamily),
				Optional.of("BUSINESS".equals(fareFamily) ? "BUSINESS" : "ECONOMY"),
				new BigDecimal("199.99"), "EUR");
	}

	private ChannelContext web() {
		return new ChannelContext(SalesChannel.WEB);
	}

	private Instant at(int step) {
		return Instant.parse("2026-08-10T10:00:00Z").plusSeconds(step * 60L);
	}
}
