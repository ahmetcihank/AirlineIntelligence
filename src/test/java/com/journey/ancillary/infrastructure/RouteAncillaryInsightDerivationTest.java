package com.journey.ancillary.infrastructure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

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
import com.journey.airlinejourney.spi.AncillarySummaryProvider;
import com.journey.ancillary.application.AncillaryRefreshService;
import com.journey.airlinejourney.infrastructure.persistence.jpa.AbstractPostgresIntegrationTest;
import com.journey.ancillary.domain.InsightConfidence;
import com.journey.ancillary.domain.RouteAncillaryInsight;
import com.journey.ancillary.domain.RouteAncillaryInsightRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Findings are rebuilt with the numbers, and the thin ones stay off the front page.
 *
 * <p>A finding is a statement about the current buckets. If it outlived them, the overview would
 * go on recommending an action for a leak that has already been fixed — which costs more trust
 * than showing nothing would.
 *
 * <p>Requires a running Docker daemon.
 */
class RouteAncillaryInsightDerivationTest extends AbstractPostgresIntegrationTest {

	/** Today, so the derivation's own thirty-day window reaches the seeded bookings. */
	private static final LocalDate TODAY = LocalDate.now(java.time.ZoneOffset.UTC);
	private static final LocalDate DEPARTURE = TODAY.plusDays(5);

	@Autowired
	private JourneyEventHistoryRepository eventHistoryRepository;
	@Autowired
	private RouteAncillaryInsightRepository insightRepository;
	@Autowired
	private AncillaryRefreshService refreshService;
	@Autowired
	private AncillarySummaryProvider summaryProvider;
	@Autowired
	private JdbcTemplate jdbcTemplate;

	@BeforeEach
	void resetDatabase() {
		jdbcTemplate.execute("TRUNCATE TABLE journey, journey_event_history, journey_signal, "
				+ "journey_insight, suggested_action, flight_retail_insight, processed_journey_event");
		jdbcTemplate.update("DELETE FROM route_meta");
		jdbcTemplate.update("DELETE FROM fare_family_includes");
		jdbcTemplate.update("DELETE FROM route_ancillary_insight");
		jdbcTemplate.update("UPDATE app_config SET value = ? WHERE key = 'ancillary_offer_tracking_since'",
				Instant.EPOCH.toString());
	}

	@Test
	void aLeakingRouteAmongEnoughPeersProducesAFinding() {
		seedPeerRoutes();
		seedLeakingRoute();
		refreshService.refresh();

		List<RouteAncillaryInsight> insights = insightRepository.findTop(50);

		assertFalse(insights.isEmpty(), "a route well below its peers should be reported");
		assertTrue(insights.stream().anyMatch(insight -> insight.route().equals("IST-CDG")),
				() -> "expected a finding for the leaking route, got "
						+ insights.stream().map(RouteAncillaryInsight::route).toList());
	}

	@Test
	void theTableIsReplacedRatherThanAddedTo() {
		seedPeerRoutes();
		seedLeakingRoute();
		refreshService.refresh();
		long afterFirst = insightRepository.count();
		assertTrue(afterFirst > 0);

		refreshService.refresh();

		assertEquals(afterFirst, insightRepository.count(),
				"a second pass over the same data must not double the findings");
	}

	@Test
	void aFixedLeakStopsBeingReported() {
		seedPeerRoutes();
		seedLeakingRoute();
		refreshService.refresh();
		assertTrue(insightRepository.count() > 0);

		// The leak is gone: every booking now takes the bag.
		jdbcTemplate.execute("TRUNCATE TABLE journey_event_history");
		jdbcTemplate.execute("TRUNCATE TABLE journey");
		seedPeerRoutes();
		seedRoute("IST-CDG", 40, 38, new BigDecimal("45.00"));
		refreshService.refresh();

		assertTrue(insightRepository.findTop(50).stream()
						.noneMatch(insight -> insight.route().equals("IST-CDG")),
				"a cell that has stopped leaking must disappear, not linger as a stale warning");
	}

	@Test
	void lowConfidenceFindingsAreStoredButKeptOffTheOverview() {
		seedPeerRoutes();
		seedLeakingRoute();
		refreshService.refresh();

		List<RouteAncillaryInsight> stored = insightRepository.findTop(50);
		AncillarySummaryProvider.AncillarySummary summary = summaryProvider.summarise();

		assertTrue(summary.topInsights().stream()
						.noneMatch(insight -> insight.confidence().equals(InsightConfidence.LOW.name())),
				"a gap drawn from a thin sample does not belong on a page nobody asked a question to reach");
		assertTrue(stored.size() >= summary.topInsights().size(),
				"low-confidence findings are hidden from the overview, not thrown away");
	}

	// --- Fixture ----------------------------------------------------------------------------------

	private void seedPeerRoutes() {
		// Five healthy peers so the leaking route has the four a median needs.
		seedRoute("IST-LHR", 40, 18, new BigDecimal("45.00"));
		seedRoute("IST-AMS", 40, 18, new BigDecimal("45.00"));
		seedRoute("IST-FRA", 40, 19, new BigDecimal("45.00"));
		seedRoute("IST-MAD", 40, 18, new BigDecimal("45.00"));
		seedRoute("IST-VIE", 40, 19, new BigDecimal("45.00"));
	}

	private void seedLeakingRoute() {
		seedRoute("IST-CDG", 40, 2, new BigDecimal("55.00"));
	}

	/** {@code bought} journeys add the bag; the rest are shown the offer and decline it. */
	private void seedRoute(String route, int bookings, int bought, BigDecimal bagPrice) {
		String origin = route.substring(0, 3);
		String destination = route.substring(4);
		FlightContext flight = new FlightContext("FL-" + route, origin, destination, DEPARTURE);

		for (int i = 0; i < bookings; i++) {
			String journeyId = route + "-J" + i;
			String passengerId = route + "-P" + i;
			Instant start = TODAY.atStartOfDay(java.time.ZoneOffset.UTC).toInstant()
					.plusSeconds(i * 60L);
			int step = 0;

			eventHistoryRepository.append(new FlightSearched(journeyId, passengerId, flight, web(),
					start.plusSeconds(step++ * 30L), journeyId + "-search", 1));
			eventHistoryRepository.append(new AncillaryOfferShown(journeyId, passengerId,
					bag(bagPrice), OfferPlacement.CHECKOUT, flight, web(),
					start.plusSeconds(step++ * 30L), journeyId + "-shown", 1));
			if (i < bought) {
				eventHistoryRepository.append(new ProductAddedToBasket(journeyId, passengerId,
						bag(bagPrice), flight, web(), start.plusSeconds(step++ * 30L),
						journeyId + "-add", 1));
			}
			eventHistoryRepository.append(new BookingCreated(journeyId, passengerId, "BKG-" + journeyId,
					flight, web(), start.plusSeconds(step * 30L), journeyId + "-booking", 1));

			jdbcTemplate.update("""
					INSERT INTO journey (journey_id, passenger_id, started_at, current_stage, basket_status,
					                     payment_status, booking_status, updated_at, fare_family)
					VALUES (?, ?, ?, 'BOOKED', 'HAS_ITEMS', 'NOT_STARTED', 'BOOKED', ?, 'BASIC')""",
					journeyId, passengerId, java.sql.Timestamp.from(start),
					java.sql.Timestamp.from(start));
		}
	}

	private static ProductContext bag(BigDecimal price) {
		return new ProductContext("bag-1", ProductType.BAG, "Checked bag 23kg", price, "EUR");
	}

	private static ChannelContext web() {
		return new ChannelContext(SalesChannel.WEB);
	}
}
