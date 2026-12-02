package com.journey.ancillary.infrastructure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import com.journey.airlinejourney.domain.journeyevent.BookingCreated;
import com.journey.airlinejourney.domain.journeyevent.ChannelContext;
import com.journey.airlinejourney.domain.journeyevent.FlightContext;
import com.journey.airlinejourney.domain.journeyevent.FlightSearched;
import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventHistoryRepository;
import com.journey.airlinejourney.domain.journeyevent.ProductAddedToBasket;
import com.journey.airlinejourney.domain.journeyevent.ProductContext;
import com.journey.airlinejourney.domain.journeyevent.ProductType;
import com.journey.airlinejourney.domain.journeyevent.SalesChannel;
import com.journey.airlinejourney.infrastructure.persistence.jpa.AbstractPostgresIntegrationTest;
import com.journey.ancillary.domain.AncillaryBucketRefresher;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Asserts what V3 actually built, and what the view says in absolute terms for one hand-written
 * journey.
 *
 * <p>{@code AncillaryBucketViewParityTest} proves the view and the calculator agree; it cannot
 * prove they agree on the right thing. This test reads the view directly with SQL and checks the
 * numbers a person would compute by hand, so a shared misreading of the specification shows up as
 * a failure rather than as agreement.
 *
 * <p>Requires a running Docker daemon.
 */
class AncillaryBucketViewTest extends AbstractPostgresIntegrationTest {

	private static final LocalDate DEPARTURE = LocalDate.of(2026, 8, 15);
	private static final FlightContext IST_LHR = new FlightContext("TK1001", "IST", "LHR", DEPARTURE);

	@Autowired
	private JourneyEventHistoryRepository eventHistoryRepository;
	@Autowired
	private AncillaryBucketRefresher refresher;
	@Autowired
	private JdbcTemplate jdbcTemplate;

	@BeforeEach
	void resetHistory() {
		jdbcTemplate.execute("TRUNCATE TABLE journey, journey_event_history, journey_signal, "
				+ "journey_insight, suggested_action, flight_retail_insight, processed_journey_event");
	}

	// --- What the migration built -----------------------------------------------------------------

	@Test
	void createsTheMaterializedViewAndItsRefreshBookkeeping() {
		assertEquals(1, count("SELECT COUNT(*) FROM pg_matviews WHERE matviewname = 'ancillary_daily_bucket'"));
		assertEquals(1, count("SELECT COUNT(*) FROM ancillary_bucket_meta"));
	}

	@Test
	void createsTheUniqueIndexThatConcurrentRefreshDependsOn() {
		// Without this index REFRESH ... CONCURRENTLY is rejected outright and the hourly job would
		// have to take a lock that blocks every reader.
		assertEquals(1, count("""
				SELECT COUNT(*) FROM pg_indexes
				 WHERE tablename = 'ancillary_daily_bucket'
				   AND indexname = 'uq_ancillary_daily_bucket'"""));
	}

	@Test
	void stopsNewDuplicateHistoryRowsAtTheDatabase() {
		JourneyEvent search = new FlightSearched("J-1", "P-1", IST_LHR, web(),
				at("2026-08-10T09:00:00Z"), "evt-unique", 1);
		eventHistoryRepository.append(search);

		assertThrows(DataIntegrityViolationException.class, () -> eventHistoryRepository.append(search),
				"a replayed event_id must be refused now that V3 added the unique index");
	}

	// --- What the view computes -------------------------------------------------------------------

	@Test
	void anEmptyHistoryLeavesTheViewEmpty() {
		refresher.refresh();

		assertEquals(0, count("SELECT COUNT(*) FROM ancillary_daily_bucket"));
	}

	@Test
	void oneBookingWithABagProducesTheExpectedRow() {
		// Searched 12 days out, booked 10 days out with a bag in the basket.
		eventHistoryRepository.append(new FlightSearched("J-1", "P-1", IST_LHR, web(),
				at("2026-08-03T09:00:00Z"), "evt-1", 1));
		eventHistoryRepository.append(new ProductAddedToBasket("J-1", "P-1",
				new ProductContext("bag-1", ProductType.BAG, "Checked bag 23kg", new BigDecimal("45.00"), "EUR"),
				IST_LHR, web(), at("2026-08-05T09:10:00Z"), "evt-2", 1));
		eventHistoryRepository.append(new BookingCreated("J-1", "P-1", "BKG-1", IST_LHR, web(),
				at("2026-08-05T09:20:00Z"), "evt-3", 1));

		refresher.refresh();

		// The booking and the basket add land on 2026-08-05 (DTD 10); the search sits on its own
		// day at DTD 12, so it is a separate grain with no bookings in it.
		Map<String, Object> bag = row("""
				SELECT * FROM ancillary_daily_bucket
				 WHERE route = 'IST-LHR' AND dtd = 10 AND product_type = 'BAG'""");

		assertEquals("8-14", bag.get("dtd_band"));
		assertEquals(LocalDate.of(2026, 8, 5), ((java.sql.Date) bag.get("bucket_date")).toLocalDate());
		assertEquals("WEB", bag.get("sales_channel"));
		assertEquals(0L, count(bag, "searches"), "the search happened two days earlier, in another bucket");
		assertEquals(1L, count(bag, "bookings"));
		assertEquals(1L, count(bag, "attached_bookings"));
		assertEquals(1L, count(bag, "attached_units"));
		assertEquals(1L, count(bag, "basket_adds"));
		assertEquals(0L, count(bag, "basket_removes"));
		assertEquals(0, new BigDecimal("45.00").compareTo((BigDecimal) bag.get("avg_price")));
		assertEquals("EUR", bag.get("currency"));

		// Every product type is present, so an untaken one reads as a zero rather than a gap.
		Map<String, Object> seat = row("""
				SELECT * FROM ancillary_daily_bucket
				 WHERE route = 'IST-LHR' AND dtd = 10 AND product_type = 'SEAT'""");
		assertEquals(1L, count(seat, "bookings"), "the denominator is the same for every product type");
		assertEquals(0L, count(seat, "attached_bookings"));
		assertNotNull(seat.get("dtd_band"));
		assertEquals(null, seat.get("avg_price"), "no seat was ever added, so there is no price to report");

		assertEquals(ProductType.values().length, count("""
				SELECT COUNT(*) FROM ancillary_daily_bucket WHERE route = 'IST-LHR' AND dtd = 10"""));
	}

	@Test
	void theSearchDayIsItsOwnBucketWithNoBookings() {
		eventHistoryRepository.append(new FlightSearched("J-1", "P-1", IST_LHR, web(),
				at("2026-08-03T09:00:00Z"), "evt-1", 1));
		eventHistoryRepository.append(new BookingCreated("J-1", "P-1", "BKG-1", IST_LHR, web(),
				at("2026-08-05T09:20:00Z"), "evt-2", 1));

		refresher.refresh();

		Map<String, Object> searchDay = row("""
				SELECT * FROM ancillary_daily_bucket
				 WHERE route = 'IST-LHR' AND dtd = 12 AND product_type = 'BAG'""");

		assertEquals(1L, count(searchDay, "searches"));
		assertEquals(0L, count(searchDay, "bookings"));
		assertEquals("8-14", searchDay.get("dtd_band"));
		assertTrue(count("SELECT COUNT(*) FROM ancillary_daily_bucket WHERE dtd = 12") > 0);
	}

	// --- Helpers ----------------------------------------------------------------------------------

	private long count(String sql) {
		Long value = jdbcTemplate.queryForObject(sql, Long.class);
		return value == null ? 0L : value;
	}

	/**
	 * Counter columns come back as different Java types depending on how PostgreSQL widened them —
	 * a plain COUNT is bigint, a SUM over bigint is numeric — and comparing the boxed values
	 * directly would fail on the type rather than on the number.
	 */
	private long count(Map<String, Object> row, String column) {
		Object value = row.get(column);
		assertNotNull(value, () -> "no value for " + column);
		return ((Number) value).longValue();
	}

	private Map<String, Object> row(String sql) {
		List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql);
		assertEquals(1, rows.size(), () -> "expected exactly one row from: " + sql);
		return rows.get(0);
	}

	private ChannelContext web() {
		return new ChannelContext(SalesChannel.WEB);
	}

	private Instant at(String isoInstant) {
		return Instant.parse(isoInstant);
	}
}
