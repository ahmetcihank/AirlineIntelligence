package com.journey.ancillary.demo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;
import com.journey.airlinejourney.domain.journeyevent.ProductType;
import com.journey.airlinejourney.infrastructure.demo.DemoDataGenerator;
import com.journey.airlinejourney.infrastructure.demo.DemoJourney;
import com.journey.airlinejourney.infrastructure.demo.DemoProperties;
import com.journey.airlinejourney.infrastructure.demo.DemoScenario;
import com.journey.airlinejourney.infrastructure.demo.DemoScenarioFactory;
import com.journey.ancillary.application.AttachRateService;
import com.journey.ancillary.application.LeakageQuery;
import com.journey.ancillary.application.LeakageReport;
import com.journey.ancillary.application.LeakageService;
import com.journey.ancillary.domain.AncillaryActionPolicy;
import com.journey.ancillary.domain.AncillaryActionType;
import com.journey.ancillary.domain.AncillaryBucket;
import com.journey.ancillary.domain.AncillaryBucketCalculator;
import com.journey.ancillary.domain.AncillaryBucketRepository;
import com.journey.ancillary.domain.AncillaryOutcome;
import com.journey.ancillary.domain.AttachRateQuery;
import com.journey.ancillary.domain.DtdBand;
import com.journey.ancillary.domain.FareFamilyCatalog;
import com.journey.ancillary.domain.LeakageCell;
import com.journey.ancillary.domain.PeerGroup;
import com.journey.ancillary.domain.PeerGroupMode;
import com.journey.ancillary.domain.PeerGroupResolver;
import com.journey.ancillary.domain.RouteMeta;
import com.journey.ancillary.domain.RouteMetaRepository;
import com.journey.ancillary.infrastructure.AncillaryDemoReferenceData;

import org.junit.jupiter.api.Test;

/**
 * The story the demo dataset is supposed to tell, measured end to end with the production
 * classifier, aggregation and leakage maths.
 *
 * <p>The demo's whole argument is that one route can lose money in three bands for three different
 * reasons, and that the system names each one. A seed change that quietly flattens that still
 * renders, still produces plausible numbers, and demonstrates nothing — which is precisely the
 * failure nobody notices in a review. This test is what notices.
 */
class DemoSeedStoryTest {

	private static final LocalDate DEPARTURE = LocalDate.of(2026, 8, 15);
	private static final LocalDate WINDOW_START = DEPARTURE.minusDays(120);

	private static final String LEAKING_ROUTE = "IST-CDG";
	private static final String LOW_SAMPLE_ROUTE = "SAW-FRA";

	@Test
	void theLeakingRouteLosesMoneyInThreeBandsForThreeDifferentReasons() {
		LeakageReport report = leakage();

		assertEquals(AncillaryOutcome.NOT_SHOWN, cell(report, DtdBand.FIFTEEN_THIRTY).dominantOutcome(),
				"15-30 days: the offer is not being rendered");
		assertEquals(AncillaryOutcome.ADDED_REMOVED, cell(report, DtdBand.FOUR_SEVEN).dominantOutcome(),
				"4-7 days: the bag goes in the basket and comes back out");
		assertEquals(AncillaryOutcome.REMOVED_AFTER_PAY_FAIL, cell(report, DtdBand.ZERO_ONE).dominantOutcome(),
				"0-1 days: the bag is what gets dropped when the payment fails");
	}

	@Test
	void eachReasonProducesItsOwnRecommendation() {
		LeakageReport report = leakage();
		AncillaryActionPolicy policy = new AncillaryActionPolicy();

		assertEquals(AncillaryActionType.SURFACE_ANCILLARY_OFFER,
				policy.recommend(cell(report, DtdBand.FIFTEEN_THIRTY)).orElseThrow().actionType());
		assertEquals(AncillaryActionType.REVIEW_ANCILLARY_PRICE,
				policy.recommend(cell(report, DtdBand.FOUR_SEVEN)).orElseThrow().actionType());
		assertEquals(AncillaryActionType.OFFER_ANCILLARY_POST_BOOKING,
				policy.recommend(cell(report, DtdBand.ZERO_ONE)).orElseThrow().actionType());
	}

	@Test
	void allThreeBandsHaveABaselineToBeMeasuredAgainst() {
		LeakageReport report = leakage();

		for (DtdBand band : List.of(DtdBand.FIFTEEN_THIRTY, DtdBand.FOUR_SEVEN, DtdBand.ZERO_ONE)) {
			LeakageCell cell = cell(report, band);
			assertFalse(cell.insufficientPeers(),
					() -> "band " + band.label() + " has no baseline, so it makes no claim at all");
			assertTrue(cell.peerCount() >= PeerGroup.MINIMUM_PEERS,
					() -> "band " + band.label() + " had only " + cell.peerCount() + " peers");
			assertFalse(cell.lowSample(),
					() -> "band " + band.label() + " is too thin to act on: "
							+ cell.eligibleBookings() + " eligible bookings");
			assertTrue(cell.isLeaking(), () -> "band " + band.label() + " shows no leak");
		}
	}

	@Test
	void theLeakingRouteHeadsTheRankedList() {
		List<LeakageCell> top = leakage().top();

		assertTrue(top.size() >= 3, "expected at least three ranked cells, got " + top.size());
		assertEquals(List.of(LEAKING_ROUTE, LEAKING_ROUTE, LEAKING_ROUTE),
				top.stream().limit(3).map(LeakageCell::route).toList(),
				"the route the demo is about should be the first thing anyone sees");
	}

	@Test
	void theBandsThatAreNotMeantToLeakAreDominatedByAPlainRefusal() {
		LeakageReport report = leakage();

		for (DtdBand band : List.of(DtdBand.TWO_THREE, DtdBand.EIGHT_FOURTEEN)) {
			assertEquals(AncillaryOutcome.SHOWN_NOT_ADDED, cell(report, band).dominantOutcome(),
					() -> "band " + band.label() + " should look ordinary, or the three dips stop "
							+ "standing out");
		}
	}

	@Test
	void theOldestBandShowsThatMeasurementHadNotStartedYet() {
		assertEquals(AncillaryOutcome.UNTRACKED, cell(leakage(), DtdBand.SIXTYONE_PLUS).dominantOutcome(),
				"bookings from before the offer event shipped are excluded, not blamed");
	}

	@Test
	void theThinRouteIsFlaggedRatherThanJudged() {
		List<LeakageCell> thin = leakage().cells().stream()
				.filter(cell -> cell.route().equals(LOW_SAMPLE_ROUTE))
				.toList();

		assertFalse(thin.isEmpty(), "the thin route should still appear on the heat map");
		assertTrue(thin.stream().allMatch(LeakageCell::lowSample));
		assertTrue(thin.stream().allMatch(cell -> cell.peerGroupMode() == PeerGroupMode.ALL),
				"the only leisure route has no comparable peer, and the report has to say so");
		assertTrue(leakage().top().stream().noneMatch(cell -> cell.route().equals(LOW_SAMPLE_ROUTE)),
				"a cell this thin must not head a list people act on");
	}

	@Test
	void theLeakingRouteChargesMoreForTheSameBag() {
		LeakageCell cell = cell(leakage(), DtdBand.FOUR_SEVEN);

		assertTrue(cell.avgPrice().compareTo(cell.peerAvgPrice()) > 0,
				() -> "expected a premium over peers, got " + cell.avgPrice() + " against "
						+ cell.peerAvgPrice());
	}

	@Test
	void theSeedIsReproducible() {
		assertEquals(seedEvents().size(), seedEvents().size());
		assertEquals(buckets(), buckets());
	}

	// --- Fixture ----------------------------------------------------------------------------------

	private LeakageCell cell(LeakageReport report, DtdBand band) {
		return report.cells().stream()
				.filter(cell -> cell.route().equals(LEAKING_ROUTE) && cell.dtdBand() == band)
				.findFirst()
				.orElseThrow(() -> new AssertionError("no cell for " + band.label()));
	}

	private LeakageReport leakage() {
		List<AncillaryBucket> buckets = buckets();
		AncillaryBucketRepository repository = new AncillaryBucketRepository() {

			@Override
			public List<AncillaryBucket> find(AttachRateQuery query) {
				return buckets.stream().filter(query::matches).toList();
			}

			@Override
			public Optional<Instant> lastRefreshedAt() {
				return Optional.empty();
			}
		};

		Clock clock = Clock.fixed(DEPARTURE.atStartOfDay(ZoneOffset.UTC).toInstant(), ZoneOffset.UTC);
		LeakageService service = new LeakageService(new AttachRateService(repository, clock),
				new PeerGroupResolver(demoRouteMeta()));

		return service.leakage(new LeakageQuery(List.of(), List.of(ProductType.BAG),
				WINDOW_START, DEPARTURE, 10, AttachRateQuery.DEFAULT_MIN_BOOKINGS));
	}

	private List<AncillaryBucket> buckets() {
		return new AncillaryBucketCalculator().calculate(seedEvents(), demoFareFamilies(),
				AncillaryDemoReferenceData.OFFER_TRACKING_SINCE);
	}

	private List<JourneyEvent> seedEvents() {
		// The processing service is never touched by buildJourneys, so a null is safe here.
		DemoDataGenerator generator = new DemoDataGenerator(null, new DemoProperties());

		List<JourneyEvent> events = new ArrayList<>();
		for (DemoScenario scenario : new DemoScenarioFactory().createDefaultScenarios()) {
			for (DemoJourney journey : generator.buildJourneys(scenario)) {
				events.addAll(journey.events());
			}
		}
		return events;
	}

	/** The same tables the demo seeder writes, so the test cannot drift away from the product. */
	private FareFamilyCatalog demoFareFamilies() {
		return new FareFamilyCatalog() {

			@Override
			public boolean includes(String fareFamily, ProductType productType) {
				return AncillaryDemoReferenceData.FARE_FAMILIES.stream()
						.anyMatch(fare -> fare.name().equals(fareFamily)
								&& fare.includes().contains(productType));
			}

			@Override
			public boolean isEmpty() {
				return false;
			}
		};
	}

	private RouteMetaRepository demoRouteMeta() {
		return new RouteMetaRepository() {

			@Override
			public Optional<RouteMeta> findByRoute(String route) {
				return AncillaryDemoReferenceData.ROUTES.stream()
						.filter(meta -> meta.route().equals(route))
						.findFirst();
			}

			@Override
			public List<RouteMeta> findAll() {
				return AncillaryDemoReferenceData.ROUTES;
			}
		};
	}
}
