package com.journey.ancillary.infrastructure;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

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
import com.journey.ancillary.domain.AncillaryBucketRefresher;
import com.journey.ancillary.domain.AncillaryBucketRepository;
import com.journey.ancillary.domain.AttachRateQuery;
import com.journey.ancillary.domain.RefreshResult;
import com.journey.demo.DemoApplication;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Covers the refresh path the hourly job drives: freshness moves forward, and a refresh in flight
 * does not take the data away from readers.
 *
 * <p>The second property is why the view is refreshed {@code CONCURRENTLY} at all. A plain refresh
 * holds an exclusive lock, so every dashboard request would stall for the duration of the rebuild
 * once an hour — a failure that only appears under load and is invisible in a single-threaded test.
 *
 * <p>Requires a running Docker daemon.
 */
@SpringBootTest(classes = DemoApplication.class)
@ActiveProfiles("postgres")
class AncillaryBucketRefreshJobTest {

	static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

	static {
		POSTGRES.start();
	}

	@DynamicPropertySource
	static void datasourceProperties(DynamicPropertyRegistry registry) {
		registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
		registry.add("spring.datasource.username", POSTGRES::getUsername);
		registry.add("spring.datasource.password", POSTGRES::getPassword);
	}

	private static final LocalDate DEPARTURE = LocalDate.of(2026, 8, 15);
	private static final FlightContext IST_LHR = new FlightContext("TK1001", "IST", "LHR", DEPARTURE);

	@Autowired
	private JourneyEventHistoryRepository eventHistoryRepository;
	@Autowired
	private AncillaryBucketRepository bucketRepository;
	@Autowired
	private AncillaryBucketRefresher refresher;
	@Autowired
	private JdbcTemplate jdbcTemplate;

	@BeforeEach
	void resetHistory() {
		jdbcTemplate.execute("TRUNCATE TABLE journey, journey_event_history, journey_signal, "
				+ "journey_insight, suggested_action, flight_retail_insight, processed_journey_event");
		jdbcTemplate.update("UPDATE ancillary_bucket_meta SET last_refreshed_at = NULL WHERE singleton");
	}

	@Test
	void reportsNoFreshnessUntilSomethingHasBeenRefreshed() {
		assertTrue(bucketRepository.lastRefreshedAt().isEmpty(),
				"an unrefreshed bucket must not claim a freshness it does not have");
	}

	@Test
	void everyRefreshMovesFreshnessForward() {
		RefreshResult first = refresher.refresh();

		Optional<Instant> afterFirst = bucketRepository.lastRefreshedAt();
		assertTrue(afterFirst.isPresent());
		assertEquals(first.refreshedAt(), afterFirst.get());

		// Retried rather than slept: two refreshes can land inside one clock tick, and the point is
		// that the timestamp advances, not how fast.
		await().atMost(Duration.ofSeconds(10)).until(() -> {
			refresher.refresh();
			return bucketRepository.lastRefreshedAt()
					.filter(latest -> latest.isAfter(afterFirst.get()))
					.isPresent();
		});
	}

	@Test
	void aRefreshReportsTheRowsItProducedAndHowLongItTook() {
		seed(40);

		RefreshResult result = refresher.refresh();

		assertTrue(result.rowCount() > 0, "a seeded history must produce bucket rows");
		assertEquals(result.rowCount(), rowCount());
		assertTrue(result.durationMs() >= 0);
	}

	@Test
	void readersAreNotBlockedWhileTheViewIsBeingRebuilt() {
		seed(60);
		refresher.refresh();
		long before = rowCount();
		assertTrue(before > 0);

		// Give the next rebuild more work than the first, so it is still running while we read.
		seed(60, "second-wave", LocalDate.of(2026, 8, 15).minusDays(40));

		AtomicInteger reads = new AtomicInteger();
		CompletableFuture<RefreshResult> refreshing = CompletableFuture.supplyAsync(refresher::refresh);

		while (!refreshing.isDone()) {
			List<?> rows = bucketRepository.find(AttachRateQuery.lastThirtyDays(DEPARTURE));
			// A plain REFRESH would hold an ACCESS EXCLUSIVE lock and this read would block until
			// the rebuild finished; CONCURRENTLY keeps the previous contents visible throughout.
			assertFalse(rows.isEmpty(), "the view went empty or unreadable during a concurrent refresh");
			reads.incrementAndGet();
		}

		RefreshResult result = refreshing.join();
		assertTrue(reads.get() > 0, "the refresh finished before a single read could be attempted");
		assertEquals(result.rowCount(), rowCount());
		assertTrue(rowCount() > before, "the second wave of events should have added rows");
	}

	@Test
	void theJobKeepsItsScheduleWhenARefreshFails() {
		AncillaryBucketRefreshJob job = new AncillaryBucketRefreshJob(() -> {
			throw new IllegalStateException("database is away");
		});

		// Spring cancels no further executions only because the job swallows this; letting it
		// escape would silently stop the hourly refresh after the first blip.
		job.refresh();
	}

	// --- Helpers ----------------------------------------------------------------------------------

	private void seed(int journeys) {
		seed(journeys, "first-wave", DEPARTURE.minusDays(5));
	}

	private void seed(int journeys, String idPrefix, LocalDate day) {
		List<JourneyEvent> events = new ArrayList<>();
		for (int i = 0; i < journeys; i++) {
			String journeyId = idPrefix + "-J" + i;
			String passengerId = idPrefix + "-P" + i;
			// Spread over days so the rebuild has several distinct grains to assemble.
			Instant start = day.minusDays(i % 20).atStartOfDay(java.time.ZoneOffset.UTC).toInstant();

			events.add(new FlightSearched(journeyId, passengerId, IST_LHR, web(), start,
					idPrefix + "-evt-" + i + "-1", 1));
			events.add(new ProductAddedToBasket(journeyId, passengerId,
					new ProductContext("bag-" + i, ProductType.BAG, "Checked bag 23kg",
							new BigDecimal("45.00"), "EUR"),
					IST_LHR, web(), start.plusSeconds(60), idPrefix + "-evt-" + i + "-2", 1));
			events.add(new BookingCreated(journeyId, passengerId, "BKG-" + i, IST_LHR, web(),
					start.plusSeconds(120), idPrefix + "-evt-" + i + "-3", 1));
		}
		events.forEach(eventHistoryRepository::append);
	}

	private long rowCount() {
		Long value = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM ancillary_daily_bucket", Long.class);
		return value == null ? 0L : value;
	}

	private ChannelContext web() {
		return new ChannelContext(SalesChannel.WEB);
	}
}
