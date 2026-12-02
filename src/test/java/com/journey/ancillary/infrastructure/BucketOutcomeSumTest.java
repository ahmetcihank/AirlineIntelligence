package com.journey.ancillary.infrastructure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import com.journey.airlinejourney.domain.journeyevent.AncillaryOfferShown;
import com.journey.airlinejourney.domain.journeyevent.BookingCreated;
import com.journey.airlinejourney.domain.journeyevent.ChannelContext;
import com.journey.airlinejourney.domain.journeyevent.FlightContext;
import com.journey.airlinejourney.domain.journeyevent.FlightSearched;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventHistoryRepository;
import com.journey.airlinejourney.domain.journeyevent.OfferPlacement;
import com.journey.airlinejourney.domain.journeyevent.ProductAddedToBasket;
import com.journey.airlinejourney.domain.journeyevent.ProductContext;
import com.journey.airlinejourney.domain.journeyevent.ProductType;
import com.journey.airlinejourney.domain.journeyevent.SalesChannel;
import com.journey.airlinejourney.infrastructure.persistence.jpa.AbstractPostgresIntegrationTest;
import com.journey.ancillary.domain.AncillaryBucketRefresher;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * The invariant the whole outcome layer rests on: in every bucket row, the seven counters add up
 * to that row's booking count.
 *
 * <p>Every booked journey is classified exactly once per product type, so a row where they do not
 * add up means a journey was either labelled twice or lost entirely — and since the counters are
 * what the leakage breakdown divides, the result would be percentages of the wrong population.
 * Nothing about that is visible in the output, which is why it is asserted on every row rather
 * than spot-checked.
 *
 * <p>Requires a running Docker daemon.
 */
class BucketOutcomeSumTest extends AbstractPostgresIntegrationTest {

	private static final LocalDate DEPARTURE = LocalDate.of(2026, 8, 15);
	private static final FlightContext FLIGHT = new FlightContext("TK1001", "IST", "LHR", DEPARTURE);

	@Autowired
	private JourneyEventHistoryRepository eventHistoryRepository;
	@Autowired
	private AncillaryBucketRefresher refresher;
	@Autowired
	private JdbcTemplate jdbcTemplate;

	@BeforeEach
	void resetDatabase() {
		jdbcTemplate.execute("TRUNCATE TABLE journey, journey_event_history, journey_signal, "
				+ "journey_insight, suggested_action, flight_retail_insight, processed_journey_event");
		jdbcTemplate.update("DELETE FROM fare_family_includes");
		jdbcTemplate.update("INSERT INTO fare_family_includes (fare_family, product_type) VALUES (?, ?)",
				"FLEX", ProductType.BAG.name());
		jdbcTemplate.update("UPDATE app_config SET value = ? WHERE key = 'ancillary_offer_tracking_since'",
				"2026-06-16T00:00:00Z");
	}

	@Test
	void everyRowsCountersAddUpToItsBookings() {
		seedMixedJourneys();
		refresher.refresh();

		List<Map<String, Object>> broken = jdbcTemplate.queryForList("""
				SELECT route, dtd, bucket_date, product_type, sales_channel, bookings,
				       bought + included_in_fare + removed_after_pay_fail + added_removed
				         + shown_not_added + not_shown + untracked AS counted
				  FROM ancillary_daily_bucket
				 WHERE bookings <> bought + included_in_fare + removed_after_pay_fail + added_removed
				         + shown_not_added + not_shown + untracked""");

		assertTrue(broken.isEmpty(), () -> "rows whose outcomes do not account for their bookings: " + broken);
		assertTrue(rowCount() > 0, "the view produced no rows, so the check proved nothing");
	}

	@Test
	void theEligibleCountExcludesExactlyTheBookingsThatWereNeverASale() {
		seedMixedJourneys();
		refresher.refresh();

		List<Map<String, Object>> broken = jdbcTemplate.queryForList("""
				SELECT * FROM ancillary_daily_bucket
				 WHERE eligible_bookings <> bookings - included_in_fare - untracked""");

		assertTrue(broken.isEmpty(), () -> "eligible_bookings disagrees with its definition: " + broken);
	}

	@Test
	void boughtMatchesTheAttachedBookingCountItIsSupposedToRestate() {
		seedMixedJourneys();
		refresher.refresh();

		Long mismatches = jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM ancillary_daily_bucket WHERE bought <> attached_bookings", Long.class);

		assertEquals(0L, mismatches,
				"BOUGHT and attached_bookings are two names for one thing, computed two ways");
	}

	// --- Fixture ----------------------------------------------------------------------------------

	/** A journey of each shape, so the counters have something of every kind to account for. */
	private void seedMixedJourneys() {
		booked("J-bought", "BASIC", at(0), true, true);
		booked("J-shown", "BASIC", at(0), true, false);
		booked("J-not-shown", "BASIC", at(0), false, false);
		booked("J-included", "FLEX", at(0), false, false);
		booked("J-untracked", "BASIC", Instant.parse("2026-06-01T09:00:00Z"), false, false);
	}

	private void booked(String journeyId, String fareFamily, Instant start, boolean offerShown,
			boolean addsBag) {

		String passengerId = "P-" + journeyId;
		int step = 0;
		eventHistoryRepository.append(new FlightSearched(journeyId, passengerId, FLIGHT, web(),
				start.plusSeconds(step++ * 60L), journeyId + "-search", 1));
		if (offerShown) {
			eventHistoryRepository.append(new AncillaryOfferShown(journeyId, passengerId, bag(),
					OfferPlacement.CHECKOUT, FLIGHT, web(), start.plusSeconds(step++ * 60L),
					journeyId + "-shown", 1));
		}
		if (addsBag) {
			eventHistoryRepository.append(new ProductAddedToBasket(journeyId, passengerId, bag(), FLIGHT,
					web(), start.plusSeconds(step++ * 60L), journeyId + "-add", 1));
		}
		eventHistoryRepository.append(new BookingCreated(journeyId, passengerId, "BKG-" + journeyId,
				FLIGHT, web(), start.plusSeconds(step * 60L), journeyId + "-booking", 1));

		jdbcTemplate.update("""
				INSERT INTO journey (journey_id, passenger_id, started_at, current_stage, basket_status,
				                     payment_status, booking_status, updated_at, fare_family)
				VALUES (?, ?, ?, 'BOOKED', 'HAS_ITEMS', 'NOT_STARTED', 'BOOKED', ?, ?)""",
				journeyId, passengerId, java.sql.Timestamp.from(start),
				java.sql.Timestamp.from(start), fareFamily);
	}

	private long rowCount() {
		Long rows = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM ancillary_daily_bucket", Long.class);
		return rows == null ? 0L : rows;
	}

	private static Instant at(int step) {
		return Instant.parse("2026-08-10T10:00:00Z").plusSeconds(step * 60L);
	}

	private static ProductContext bag() {
		return new ProductContext("bag-1", ProductType.BAG, "Checked bag 23kg",
				new BigDecimal("45.00"), "EUR");
	}

	private static ChannelContext web() {
		return new ChannelContext(SalesChannel.WEB);
	}
}
