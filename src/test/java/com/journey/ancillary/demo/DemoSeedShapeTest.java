package com.journey.ancillary.demo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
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
import com.journey.ancillary.application.AttachRateReport;
import com.journey.ancillary.application.AttachRateService;
import com.journey.ancillary.domain.AncillaryBucket;
import com.journey.ancillary.domain.AncillaryBucketCalculator;
import com.journey.ancillary.domain.AncillaryBucketRepository;
import com.journey.ancillary.domain.AttachRateCell;
import com.journey.ancillary.domain.AttachRateGrouping;
import com.journey.ancillary.domain.AttachRateQuery;
import com.journey.ancillary.domain.DtdBand;

import org.junit.jupiter.api.Test;

/**
 * Pins the story the demo dataset is supposed to tell, measured with the production calculator and
 * the production aggregation rather than by inspecting the generator.
 *
 * <p>A demo seed that silently loses its shape — the leaking band levels out, or the thin route
 * grows past the sample threshold — is worse than no demo at all: the screens still render and the
 * numbers are still plausible, so nobody notices the thing being demonstrated has gone.
 */
class DemoSeedShapeTest {

	private static final LocalDate DEPARTURE = LocalDate.of(2026, 8, 15);

	/** Wide enough to cover every day the booking curve can reach. */
	private static final LocalDate WINDOW_START = DEPARTURE.minusDays(120);

	private static final String HEALTHY_ROUTE = "IST-LHR";
	private static final String LEAKING_ROUTE = "IST-CDG";
	private static final String LOW_SAMPLE_ROUTE = "SAW-FRA";

	@Test
	void theLeakingRouteDipsInTheFourToSevenBandOnEnoughBookingsToBelieve() {
		AttachRateCell leaking = bagCell(report(LEAKING_ROUTE), DtdBand.FOUR_SEVEN);

		assertTrue(leaking.eligibleBookings() >= 40,
				() -> "the 4-7 band needs a believable sample, was " + leaking.eligibleBookings()
						+ " eligible bookings");
		assertTrue(rate(leaking) < 0.25,
				() -> "bag attach in the 4-7 band should have collapsed, was " + rate(leaking));
		assertTrue(!leaking.lowSample(),
				"a cell this size must not be flagged lowSample, or the dip reads as noise");
	}

	/** The three bands the demo deliberately breaks, each for a different reason. */
	private static final Set<DtdBand> LEAKING_BANDS =
			Set.of(DtdBand.FIFTEEN_THIRTY, DtdBand.FOUR_SEVEN, DtdBand.ZERO_ONE);

	@Test
	void theLeakingRouteLooksNormalInEveryBandItIsNotMeantToLeakIn() {
		AttachRateReport leaking = report(LEAKING_ROUTE);
		AttachRateReport healthy = report(HEALTHY_ROUTE);

		for (DtdBand band : DtdBand.values()) {
			if (LEAKING_BANDS.contains(band)) {
				continue;
			}
			AttachRateCell cell = bagCell(leaking, band);
			if (cell.eligibleBookings() < 20) {
				continue; // too thin to assert a rate on
			}
			// Close to the control route, so a flight-level average hides all three dips.
			double reference = rate(bagCell(healthy, band));
			assertTrue(rate(cell) > reference - 0.12,
					() -> "band " + band.label() + " should track the healthy curve, was "
							+ rate(cell) + " against " + reference);
		}
	}

	@Test
	void theLeakingRouteChargesMoreForTheSameBag() {
		BigDecimal leaking = bagCell(report(LEAKING_ROUTE), DtdBand.FOUR_SEVEN).avgPrice();
		BigDecimal healthy = bagCell(report(HEALTHY_ROUTE), DtdBand.FOUR_SEVEN).avgPrice();

		assertNotNull(leaking);
		assertNotNull(healthy);
		assertTrue(leaking.compareTo(healthy) > 0,
				() -> "the leaking route should be dearer: " + leaking + " vs " + healthy);
	}

	@Test
	void theHealthyRouteAttachRisesTowardsDeparture() {
		AttachRateReport healthy = report(HEALTHY_ROUTE);

		double farOut = rate(bagCell(healthy, DtdBand.THIRTYONE_SIXTY));
		double lastMinute = rate(bagCell(healthy, DtdBand.ZERO_ONE));

		assertTrue(lastMinute > farOut,
				() -> "attach should climb towards departure, was " + farOut + " then " + lastMinute);
	}

	@Test
	void theLowSampleRouteStaysUnderTheDefaultThreshold() {
		AttachRateReport lowSample = report(LOW_SAMPLE_ROUTE);

		assertTrue(lowSample.totals().bookings() < 20,
				() -> "the low-sample route must stay thin, had " + lowSample.totals().bookings() + " bookings");
		assertTrue(lowSample.cells().stream().allMatch(AttachRateCell::lowSample),
				"every cell of the low-sample route should be flagged");
	}

	@Test
	void theSeedIsReproducible() {
		assertEquals(seedEvents().size(), seedEvents().size());
		assertEquals(buckets(), buckets());
	}

	// --- Fixture ----------------------------------------------------------------------------------

	private AttachRateReport report(String route) {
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

		AttachRateService service = new AttachRateService(repository,
				Clock.fixed(DEPARTURE.atStartOfDay(ZoneOffset.UTC).toInstant(), ZoneOffset.UTC));

		return service.attachRate(new AttachRateQuery(List.of(route), List.of(), List.of(),
				WINDOW_START, DEPARTURE, AttachRateGrouping.DTD_BAND, AttachRateQuery.DEFAULT_MIN_BOOKINGS));
	}

	private AttachRateCell bagCell(AttachRateReport report, DtdBand band) {
		return report.cells().stream()
				.filter(cell -> cell.productType() == ProductType.BAG && cell.dtdBand() == band)
				.findFirst()
				.orElseThrow(() -> new AssertionError("No BAG cell for band " + band.label()));
	}

	private double rate(AttachRateCell cell) {
		return cell.attachRate().orElseThrow(() -> new AssertionError("No attach rate on " + cell)).doubleValue();
	}

	private List<AncillaryBucket> buckets() {
		return new AncillaryBucketCalculator().calculate(seedEvents());
	}

	private List<JourneyEvent> seedEvents() {
		DemoProperties properties = new DemoProperties();
		// The processing service is never touched by buildJourneys, so a null is safe here.
		DemoDataGenerator generator = new DemoDataGenerator(null, properties);

		List<JourneyEvent> events = new ArrayList<>();
		for (DemoScenario scenario : new DemoScenarioFactory().createDefaultScenarios()) {
			for (DemoJourney journey : generator.buildJourneys(scenario)) {
				events.addAll(journey.events());
			}
		}
		return events;
	}
}
