package com.journey.ancillary.application;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.journey.airlinejourney.domain.journeyevent.ProductType;
import com.journey.airlinejourney.domain.journeyevent.SalesChannel;
import com.journey.ancillary.domain.AncillaryBucket;
import com.journey.ancillary.domain.AncillaryBucketRepository;
import com.journey.ancillary.domain.AttachRateCell;
import com.journey.ancillary.domain.AttachRateGrouping;
import com.journey.ancillary.domain.AttachRateQuery;
import com.journey.ancillary.domain.DtdBand;
import com.journey.ancillary.domain.OutcomeCounts;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Read-only use case behind {@code GET /ancillary/attach-rate}. It reads buckets through the port
 * and collapses them to the cut the caller asked for; it derives no insight, writes nothing and
 * publishes no events.
 *
 * <p>Aggregation happens here rather than in SQL on purpose. The view's grain is fixed while the
 * slice a caller wants is not, so pushing every combination into the query would mean a new query
 * per question and a second implementation for the in-memory profile. One route over ninety days
 * across every product type and channel is a few thousand rows — small enough that collapsing them
 * in Java is both simpler and profile-independent.
 */
@Service
public class AttachRateService {

	private final AncillaryBucketRepository repository;
	private final Clock clock;

	public AttachRateService(AncillaryBucketRepository repository, Clock clock) {
		this.repository = repository;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public AttachRateReport attachRate(AttachRateQuery query) {
		if (query == null) {
			throw new IllegalArgumentException("query cannot be null");
		}

		List<AncillaryBucket> buckets = repository.find(query);
		// No refresh has run yet (or the profile has no bucket table to refresh): the numbers were
		// computed just now, so "now" is the honest answer rather than a missing field.
		Instant asOf = repository.lastRefreshedAt().orElseGet(clock::instant);

		return new AttachRateReport(asOf, query.from(), query.to(), query.groupBy(),
				cells(buckets, query), totals(buckets));
	}

	// --- Cells ------------------------------------------------------------------------------------

	private List<AttachRateCell> cells(List<AncillaryBucket> buckets, AttachRateQuery query) {
		Map<CellKey, CellAccumulator> accumulators = new LinkedHashMap<>();

		for (AncillaryBucket bucket : buckets) {
			CellKey key = cellKey(bucket, query.groupBy());
			accumulators.computeIfAbsent(key, ignored -> new CellAccumulator()).add(bucket);
		}

		List<AttachRateCell> cells = new ArrayList<>(accumulators.size());
		accumulators.forEach((key, accumulator) -> cells.add(accumulator.toCell(key, query.minBookings())));

		cells.sort(Comparator.comparing(AttachRateCell::route)
				.thenComparingInt(AttachRateService::dtdSortKey)
				.thenComparing(AttachRateCell::productType));
		return cells;
	}

	private CellKey cellKey(AncillaryBucket bucket, AttachRateGrouping groupBy) {
		return groupBy == AttachRateGrouping.DTD
				? new CellKey(bucket.route(), bucket.dtd(), null, bucket.productType())
				: new CellKey(bucket.route(), null, bucket.dtdBand(), bucket.productType());
	}

	private static int dtdSortKey(AttachRateCell cell) {
		return cell.dtd() != null ? cell.dtd() : cell.dtdBand().ordinal();
	}

	// --- Totals -----------------------------------------------------------------------------------

	/**
	 * The booking count is the same on every product-type row of a cell, so summing rows would
	 * multiply it by the number of product types. Collapse to the view's own grain first, then sum.
	 */
	private AttachRateTotals totals(List<AncillaryBucket> buckets) {
		Map<GrainKey, Long> bookingsByGrain = new HashMap<>();
		Map<ProductType, Long> attachedByProductType = new EnumMap<>(ProductType.class);
		// Eligibility is per product type - a fare that includes a bag does not include a meal -
		// so each type keeps its own denominator rather than sharing the grand total.
		Map<ProductType, Long> eligibleByProductType = new EnumMap<>(ProductType.class);

		for (AncillaryBucket bucket : buckets) {
			bookingsByGrain.merge(
					new GrainKey(bucket.route(), bucket.dtd(), bucket.bucketDate(), bucket.salesChannel()),
					bucket.bookings(), Math::max);
			attachedByProductType.merge(bucket.productType(), bucket.attachedBookings(), Long::sum);
			eligibleByProductType.merge(bucket.productType(), bucket.eligibleBookings(), Long::sum);
		}

		long bookings = bookingsByGrain.values().stream().mapToLong(Long::longValue).sum();

		Map<ProductType, ProductTypeTotal> byProductType = new EnumMap<>(ProductType.class);
		attachedByProductType.forEach((productType, attached) -> byProductType.put(productType,
				new ProductTypeTotal(attached, AncillaryBucket.attachRate(attached,
						eligibleByProductType.getOrDefault(productType, 0L)))));

		return new AttachRateTotals(bookings, byProductType);
	}

	// --- Internal value types ---------------------------------------------------------------------

	private record CellKey(String route, Integer dtd, DtdBand dtdBand, ProductType productType) {
	}

	private record GrainKey(String route, int dtd, LocalDate bucketDate, SalesChannel salesChannel) {
	}

	/**
	 * Running sums for one output cell. Prices are weighted by the number of adds behind them, so a
	 * bucket with three sales counts three times as much as one with a single sale.
	 */
	private static final class CellAccumulator {

		private long bookings;
		private long attachedBookings;
		private OutcomeCounts outcomes = OutcomeCounts.EMPTY;
		private long pricedAdds;
		private BigDecimal weightedPrice = BigDecimal.ZERO;
		private final Map<String, Long> currencyWeights = new LinkedHashMap<>();

		void add(AncillaryBucket bucket) {
			bookings += bucket.bookings();
			attachedBookings += bucket.attachedBookings();
			outcomes = outcomes.plus(bucket.outcomes());
			if (bucket.avgPrice() != null && bucket.basketAdds() > 0) {
				weightedPrice = weightedPrice.add(bucket.avgPrice().multiply(BigDecimal.valueOf(bucket.basketAdds())));
				pricedAdds += bucket.basketAdds();
			}
			if (bucket.currency() != null && bucket.basketAdds() > 0) {
				currencyWeights.merge(bucket.currency(), bucket.basketAdds(), Long::sum);
			}
		}

		AttachRateCell toCell(CellKey key, int minBookings) {
			// The threshold is applied to the eligible count, not the raw one: a cell whose
			// bookings were mostly bag-inclusive fares has a thin sample however busy it looks.
			long eligible = outcomes.eligible();
			return new AttachRateCell(key.route(), key.dtd(), key.dtdBand(), key.productType(),
					bookings, eligible, attachedBookings, outcomes,
					AncillaryBucket.attachRate(attachedBookings, eligible),
					averagePrice(), dominantCurrency(), eligible < minBookings);
		}

		private BigDecimal averagePrice() {
			if (pricedAdds == 0) {
				return null;
			}
			return weightedPrice.divide(BigDecimal.valueOf(pricedAdds), 2, RoundingMode.HALF_UP);
		}

		private String dominantCurrency() {
			return currencyWeights.entrySet().stream()
					.sorted(Map.Entry.<String, Long>comparingByValue().reversed()
							.thenComparing(Map.Entry.comparingByKey()))
					.map(Map.Entry::getKey)
					.findFirst()
					.orElse(null);
		}
	}
}
