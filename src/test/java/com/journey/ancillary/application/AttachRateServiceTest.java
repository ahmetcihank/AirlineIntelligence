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
import com.journey.ancillary.domain.AttachRateCell;
import com.journey.ancillary.domain.AttachRateGrouping;
import com.journey.ancillary.domain.AttachRateQuery;
import com.journey.ancillary.domain.OutcomeCounts;
import com.journey.ancillary.domain.DtdBand;

import org.junit.jupiter.api.Test;

/** Aggregation rules of the read use case, independent of where the buckets came from. */
class AttachRateServiceTest {

	private static final Instant NOW = Instant.parse("2026-11-19T14:07:00Z");
	private static final LocalDate DAY = LocalDate.of(2026, 11, 18);
	private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

	@Test
	void collapsesEveryDtdInABandOntoOneCell() {
		// DTD 5 and 6 are both in the 4-7 band, on different days and channels.
		AttachRateService service = serviceReturning(
				bucket(5, ProductType.BAG, SalesChannel.WEB, 100, 30),
				bucket(6, ProductType.BAG, SalesChannel.MOBILE, 100, 20));

		AttachRateReport report = service.attachRate(query(AttachRateGrouping.DTD_BAND, 20));

		AttachRateCell bag = cell(report, ProductType.BAG);
		assertEquals(DtdBand.FOUR_SEVEN, bag.dtdBand());
		assertEquals(200, bag.bookings());
		assertEquals(50, bag.attachedBookings());
		assertEquals(Optional.of(new BigDecimal("0.2500")), bag.attachRate());
	}

	@Test
	void keepsRawDtdApartWhenAskedFor() {
		AttachRateService service = serviceReturning(
				bucket(5, ProductType.BAG, SalesChannel.WEB, 100, 30),
				bucket(6, ProductType.BAG, SalesChannel.WEB, 100, 20));

		AttachRateReport report = service.attachRate(query(AttachRateGrouping.DTD, 20));

		List<AttachRateCell> bagCells = report.cells().stream()
				.filter(c -> c.productType() == ProductType.BAG).toList();
		assertEquals(2, bagCells.size());
		assertEquals(5, bagCells.get(0).dtd());
		assertEquals(6, bagCells.get(1).dtd());
	}

	@Test
	void doesNotMultiplyTheBookingTotalByTheNumberOfProductTypes() {
		// One grain, every product type reported on it: the booking count must still be 100.
		List<AncillaryBucket> oneGrainEveryProduct = new ArrayList<>();
		for (ProductType productType : ProductType.values()) {
			oneGrainEveryProduct.add(bucket(5, productType, SalesChannel.WEB, 100,
					productType == ProductType.BAG ? 30 : 0));
		}
		AttachRateService service = serviceReturning(oneGrainEveryProduct.toArray(AncillaryBucket[]::new));

		AttachRateReport report = service.attachRate(query(AttachRateGrouping.DTD_BAND, 20));

		assertEquals(100, report.totals().bookings(),
				"the grain's bookings repeat per product row and must be counted once");
		assertEquals(30, report.totals().byProductType().get(ProductType.BAG).attachedBookings());
		assertEquals(Optional.of(new BigDecimal("0.3000")),
				report.totals().byProductType().get(ProductType.BAG).attachRate());
	}

	@Test
	void flagsThinSamplesWithoutHidingTheirRate() {
		AttachRateService service = serviceReturning(bucket(5, ProductType.BAG, SalesChannel.WEB, 10, 4));

		AttachRateCell bag = cell(service.attachRate(query(AttachRateGrouping.DTD_BAND, 20)), ProductType.BAG);

		assertTrue(bag.lowSample());
		assertEquals(Optional.of(new BigDecimal("0.4000")), bag.attachRate(),
				"a low sample is labelled, not withheld");
	}

	@Test
	void leavesTheRateAbsentWhenThereAreNoBookings() {
		AttachRateService service = serviceReturning(bucket(5, ProductType.SEAT, SalesChannel.WEB, 0, 0));

		AttachRateCell seat = cell(service.attachRate(query(AttachRateGrouping.DTD_BAND, 20)), ProductType.SEAT);

		assertTrue(seat.attachRate().isEmpty());
		assertTrue(seat.lowSample());
	}

	@Test
	void reportsWhenTheBucketWasLastRebuilt() {
		Instant refreshedAt = Instant.parse("2026-11-19T13:07:00Z");
		AttachRateService service = new AttachRateService(
				new StubRepository(List.of(bucket(5, ProductType.BAG, SalesChannel.WEB, 100, 30)),
						Optional.of(refreshedAt)),
				CLOCK);

		assertEquals(refreshedAt, service.attachRate(query(AttachRateGrouping.DTD_BAND, 20)).asOf());
	}

	@Test
	void fallsBackToNowWhenNothingHasEverBeenRefreshed() {
		AttachRateService service = new AttachRateService(
				new StubRepository(List.of(bucket(5, ProductType.BAG, SalesChannel.WEB, 100, 30)),
						Optional.empty()),
				CLOCK);

		assertEquals(NOW, service.attachRate(query(AttachRateGrouping.DTD_BAND, 20)).asOf(),
				"computed on the spot, so now is the honest answer");
		assertFalse(service.attachRate(query(AttachRateGrouping.DTD_BAND, 20)).cells().isEmpty());
	}

	// --- helpers ------------------------------------------------------------------------------

	private AttachRateService serviceReturning(AncillaryBucket... buckets) {
		return new AttachRateService(new StubRepository(List.of(buckets), Optional.of(NOW)), CLOCK);
	}

	private AttachRateQuery query(AttachRateGrouping groupBy, int minBookings) {
		return new AttachRateQuery(List.of(), List.of(), List.of(),
				DAY.minusDays(30), DAY.plusDays(1), groupBy, minBookings);
	}

	private AttachRateCell cell(AttachRateReport report, ProductType productType) {
		return report.cells().stream()
				.filter(c -> c.productType() == productType)
				.findFirst()
				.orElseThrow(() -> new AssertionError("no cell for " + productType));
	}

	/**
	 * Every booking eligible: buyers are BOUGHT, the rest saw the offer and passed. Keeps these
	 * tests about aggregation, with the eligibility rules exercised where they live.
	 */
	private AncillaryBucket bucket(int dtd, ProductType productType, SalesChannel channel,
			long bookings, long attachedBookings) {
		OutcomeCounts outcomes = new OutcomeCounts(attachedBookings, 0, 0, 0,
				bookings - attachedBookings, 0, 0);
		return new AncillaryBucket("IST-LHR", dtd, null, DAY, productType, channel,
				0, bookings, attachedBookings, attachedBookings, outcomes, attachedBookings, 0,
				new BigDecimal("45.00"), "EUR");
	}

	/** A cell whose fares already included the product: eligible is smaller than bookings. */
	private AncillaryBucket bucketWithIncludedFares(int dtd, ProductType productType, SalesChannel channel,
			long bookings, long attachedBookings, long includedInFare) {
		OutcomeCounts outcomes = new OutcomeCounts(attachedBookings, includedInFare, 0, 0,
				bookings - attachedBookings - includedInFare, 0, 0);
		return new AncillaryBucket("IST-LHR", dtd, null, DAY, productType, channel,
				0, bookings, attachedBookings, attachedBookings, outcomes, attachedBookings, 0,
				new BigDecimal("45.00"), "EUR");
	}

	private record StubRepository(List<AncillaryBucket> buckets, Optional<Instant> refreshedAt)
			implements AncillaryBucketRepository {

		@Override
		public List<AncillaryBucket> find(AttachRateQuery query) {
			return buckets.stream().filter(query::matches).toList();
		}

		@Override
		public Optional<Instant> lastRefreshedAt() {
			return refreshedAt;
		}
	}
}
