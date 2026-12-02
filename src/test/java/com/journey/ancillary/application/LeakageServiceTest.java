package com.journey.ancillary.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.journey.airlinejourney.domain.journeyevent.ProductType;
import com.journey.airlinejourney.domain.journeyevent.SalesChannel;
import com.journey.ancillary.domain.AncillaryBucket;
import com.journey.ancillary.domain.AncillaryBucketRepository;
import com.journey.ancillary.domain.AncillaryOutcome;
import com.journey.ancillary.domain.AttachRateQuery;
import com.journey.ancillary.domain.DtdBand;
import com.journey.ancillary.domain.LeakageCell;
import com.journey.ancillary.domain.OutcomeCounts;
import com.journey.ancillary.domain.PeerGroupMode;
import com.journey.ancillary.domain.PeerGroupResolver;
import com.journey.ancillary.domain.RouteMeta;
import com.journey.ancillary.domain.RouteMetaRepository;

import org.junit.jupiter.api.Test;

/**
 * Turning a rate gap into money.
 *
 * <p>Most of what can go wrong here is quiet: a baseline that includes the route it is judging, a
 * gap counted in the wrong direction, two currencies added together. None of those produce an
 * error — they produce a confident wrong number, which is why each gets its own test.
 */
class LeakageServiceTest {

	private static final LocalDate DAY = LocalDate.of(2026, 8, 10);
	private static final Instant NOW = DAY.atStartOfDay(ZoneOffset.UTC).toInstant();

	@Test
	void theBaselineIsTheMedianOfPeersAndNotThisRoute() {
		// Peers sit at 40%, 44% and 46%; the route itself is at 18% and must not drag that down.
		LeakageCell cell = leakageFor("IST-CDG", buckets(
				bucket("IST-CDG", 100, 18, "55.00", "EUR"),
				bucket("IST-LHR", 100, 40, "45.00", "EUR"),
				bucket("IST-AMS", 100, 44, "45.00", "EUR"),
				bucket("IST-FRA", 100, 46, "45.00", "EUR"),
				bucket("IST-MAD", 100, 44, "45.00", "EUR")));

		assertEquals(new BigDecimal("0.4400"), cell.expectedRate().orElseThrow());
		assertEquals(4, cell.peerCount());
	}

	@Test
	void anEvenNumberOfPeersAveragesTheTwoInTheMiddle() {
		LeakageCell cell = leakageFor("IST-CDG", buckets(
				bucket("IST-CDG", 100, 18, "55.00", "EUR"),
				bucket("IST-LHR", 100, 40, "45.00", "EUR"),
				bucket("IST-AMS", 100, 42, "45.00", "EUR"),
				bucket("IST-FRA", 100, 46, "45.00", "EUR"),
				bucket("IST-MAD", 100, 48, "45.00", "EUR"),
				bucket("IST-BCN", 100, 50, "45.00", "EUR")));

		// Five peers sorted: .40 .42 .46 .48 .50 -> the middle one.
		assertEquals(new BigDecimal("0.4600"), cell.expectedRate().orElseThrow());
	}

	@Test
	void moneyIsTheRoundedShortfallTimesThePriceThesePassengersSaw() {
		LeakageCell cell = leakageFor("IST-CDG", buckets(
				bucket("IST-CDG", 380, 68, "55.00", "EUR"),
				bucket("IST-LHR", 100, 45, "45.00", "EUR"),
				bucket("IST-AMS", 100, 45, "45.00", "EUR"),
				bucket("IST-FRA", 100, 45, "45.00", "EUR"),
				bucket("IST-MAD", 100, 45, "45.00", "EUR")));

		// 68/380 = .1789 against .45 -> .2711 x 380 = 103 bags at this cell's own 55 EUR.
		assertEquals(103, cell.leakedBookings());
		assertEquals(0, new BigDecimal("5665.00").compareTo(cell.leakedAmount()));
		assertEquals(LeakageCell.PriceBasis.CELL, cell.priceBasis());
	}

	@Test
	void tooFewPeersMeansNoClaimRatherThanAGuess() {
		LeakageCell cell = leakageFor("IST-CDG", buckets(
				bucket("IST-CDG", 100, 18, "55.00", "EUR"),
				bucket("IST-LHR", 100, 45, "45.00", "EUR"),
				bucket("IST-AMS", 100, 45, "45.00", "EUR")));

		assertTrue(cell.insufficientPeers());
		assertTrue(cell.expectedRate().isEmpty());
		assertEquals(0, cell.leakedBookings(), "no baseline means no shortfall to report");
	}

	@Test
	void aRouteDoingBetterThanItsPeersLeaksNothing() {
		LeakageCell cell = leakageFor("IST-CDG", buckets(
				bucket("IST-CDG", 100, 60, "45.00", "EUR"),
				bucket("IST-LHR", 100, 40, "45.00", "EUR"),
				bucket("IST-AMS", 100, 41, "45.00", "EUR"),
				bucket("IST-FRA", 100, 42, "45.00", "EUR"),
				bucket("IST-MAD", 100, 43, "45.00", "EUR")));

		assertEquals(0, cell.leakedBookings(), "a negative gap is not negative leakage");
		assertFalse(cell.isLeaking());
	}

	@Test
	void aCellWhereNobodyEverAddedTheProductIsPricedFromItsPeers() {
		// The visibility-gap case: no adds means no observed price, and reporting no money at all
		// would bury the cell that most deserves attention.
		LeakageCell cell = leakageFor("IST-CDG", buckets(
				bucketWithoutPrice("IST-CDG", 100, 0),
				bucket("IST-LHR", 100, 40, "45.00", "EUR"),
				bucket("IST-AMS", 100, 40, "45.00", "EUR"),
				bucket("IST-FRA", 100, 40, "45.00", "EUR"),
				bucket("IST-MAD", 100, 40, "45.00", "EUR")));

		assertEquals(LeakageCell.PriceBasis.PEER_MEDIAN, cell.priceBasis());
		assertEquals(0, new BigDecimal("45.00").compareTo(cell.peerAvgPrice()));
		assertEquals(0, new BigDecimal("1800.00").compareTo(cell.leakedAmount()));
	}

	@Test
	void currenciesAreTotalledApart() {
		LeakageReport report = leakage(buckets(
				bucket("IST-CDG", 100, 10, "55.00", "EUR"),
				bucket("IST-LHR", 100, 40, "45.00", "EUR"),
				bucket("IST-AMS", 100, 40, "45.00", "EUR"),
				bucket("IST-FRA", 100, 40, "45.00", "EUR"),
				bucket("IST-MAD", 100, 40, "45.00", "EUR"),
				bucket("SAW-IZM", 100, 10, "900.00", "TRY"),
				bucket("SAW-ADB", 100, 40, "900.00", "TRY"),
				bucket("SAW-ESB", 100, 40, "900.00", "TRY"),
				bucket("SAW-AYT", 100, 40, "900.00", "TRY"),
				bucket("SAW-DLM", 100, 40, "900.00", "TRY")));

		assertEquals(2, report.totals().size());
		assertTrue(report.totals().containsKey("EUR"));
		assertTrue(report.totals().containsKey("TRY"),
				"a single mixed total would be worse than no total at all");
	}

	@Test
	void theRankedListLeavesOutCellsTooThinToActOn() {
		LeakageReport report = leakage(buckets(
				bucket("IST-CDG", 5, 0, "55.00", "EUR"),
				bucket("IST-LHR", 100, 45, "45.00", "EUR"),
				bucket("IST-AMS", 100, 45, "45.00", "EUR"),
				bucket("IST-FRA", 100, 45, "45.00", "EUR"),
				bucket("IST-MAD", 100, 45, "45.00", "EUR")));

		assertTrue(report.top().isEmpty(), "five bookings is not evidence of anything");
		assertTrue(report.cells().stream().anyMatch(cell -> cell.route().equals("IST-CDG")),
				"it still belongs on the heat map, flagged");
	}

	@Test
	void aFilteredReportStillDrawsItsBaselineFromEveryRoute() {
		LeakageReport report = leakage(List.of("IST-CDG"), buckets(
				bucket("IST-CDG", 100, 18, "55.00", "EUR"),
				bucket("IST-LHR", 100, 45, "45.00", "EUR"),
				bucket("IST-AMS", 100, 45, "45.00", "EUR"),
				bucket("IST-FRA", 100, 45, "45.00", "EUR"),
				bucket("IST-MAD", 100, 45, "45.00", "EUR")));

		assertEquals(1, report.cells().size());
		assertEquals(4, report.cells().get(0).peerCount(),
				"narrowing the output must not narrow what the route is measured against");
	}

	// --- Fixture ----------------------------------------------------------------------------------

	private LeakageCell leakageFor(String route, List<AncillaryBucket> buckets) {
		return leakage(buckets).cells().stream()
				.filter(cell -> cell.route().equals(route))
				.findFirst()
				.orElseThrow(() -> new AssertionError("no cell for " + route));
	}

	private LeakageReport leakage(List<AncillaryBucket> buckets) {
		return leakage(List.of(), buckets);
	}

	private LeakageReport leakage(List<String> routes, List<AncillaryBucket> buckets) {
		AncillaryBucketRepository repository = new AncillaryBucketRepository() {

			@Override
			public List<AncillaryBucket> find(AttachRateQuery query) {
				return buckets.stream().filter(query::matches).toList();
			}

			@Override
			public Optional<Instant> lastRefreshedAt() {
				return Optional.of(NOW);
			}
		};

		AttachRateService attachRateService = new AttachRateService(repository,
				Clock.fixed(NOW, ZoneOffset.UTC));
		// No route classification: every other route is a peer, and the report says so.
		PeerGroupResolver resolver = new PeerGroupResolver(new RouteMetaRepository() {

			@Override
			public Optional<RouteMeta> findByRoute(String route) {
				return Optional.empty();
			}

			@Override
			public List<RouteMeta> findAll() {
				return List.of();
			}
		});

		LeakageReport report = new LeakageService(attachRateService, resolver)
				.leakage(new LeakageQuery(routes, List.of(ProductType.BAG),
						DAY.minusDays(30), DAY.plusDays(1), 10, 20));
		assertEquals(PeerGroupMode.ALL, report.peerGroupMode());
		return report;
	}

	private List<AncillaryBucket> buckets(AncillaryBucket... buckets) {
		return new ArrayList<>(List.of(buckets));
	}

	/** Every booking eligible; the non-buyers all saw the offer and passed. */
	private AncillaryBucket bucket(String route, long bookings, long bought, String price, String currency) {
		return bucket(route, bookings, bought, new BigDecimal(price), currency);
	}

	private AncillaryBucket bucketWithoutPrice(String route, long bookings, long bought) {
		return bucket(route, bookings, bought, (BigDecimal) null, null);
	}

	private AncillaryBucket bucket(String route, long bookings, long bought, BigDecimal price,
			String currency) {
		OutcomeCounts outcomes = OutcomeCounts.of(java.util.Map.of(
				AncillaryOutcome.BOUGHT, bought,
				AncillaryOutcome.SHOWN_NOT_ADDED, bookings - bought));
		return new AncillaryBucket(route, 5, DtdBand.FOUR_SEVEN, DAY, ProductType.BAG,
				SalesChannel.WEB, 0, bookings, bought, bought, outcomes, bought, 0, price, currency);
	}
}
