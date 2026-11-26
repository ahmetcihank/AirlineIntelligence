package com.journey.ancillary.domain;

import java.time.LocalDate;
import java.util.List;

import com.journey.airlinejourney.domain.journeyevent.ProductType;
import com.journey.airlinejourney.domain.journeyevent.SalesChannel;

/**
 * Filter and cut for one attach-rate read.
 *
 * <p>An empty filter list means "every value", not "no values", so omitting a request parameter
 * widens the query instead of emptying the result.
 *
 * @param minBookings cells below this threshold are flagged {@code lowSample}; the rate itself is
 *                    never hidden. What to do about a thin sample is a presentation decision, and
 *                    a backend that silently withholds numbers is harder to trust than one that
 *                    labels them.
 */
public record AttachRateQuery(
		List<String> routes,
		List<ProductType> productTypes,
		List<SalesChannel> salesChannels,
		LocalDate from,
		LocalDate to,
		AttachRateGrouping groupBy,
		int minBookings
) {

	public static final AttachRateGrouping DEFAULT_GROUPING = AttachRateGrouping.DTD_BAND;
	public static final int DEFAULT_MIN_BOOKINGS = 20;
	public static final int DEFAULT_WINDOW_DAYS = 30;

	public AttachRateQuery {
		if (from == null || to == null) {
			throw new IllegalArgumentException("from and to are required");
		}
		if (to.isBefore(from)) {
			throw new IllegalArgumentException("to cannot be before from");
		}
		if (minBookings < 0) {
			throw new IllegalArgumentException("minBookings cannot be negative");
		}
		groupBy = groupBy == null ? DEFAULT_GROUPING : groupBy;
		routes = routes == null ? List.of() : List.copyOf(routes);
		productTypes = productTypes == null ? List.of() : List.copyOf(productTypes);
		salesChannels = salesChannels == null ? List.of() : List.copyOf(salesChannels);
	}

	/** The last {@value #DEFAULT_WINDOW_DAYS} days ending on the given day, unfiltered, banded. */
	public static AttachRateQuery lastThirtyDays(LocalDate today) {
		return new AttachRateQuery(List.of(), List.of(), List.of(),
				today.minusDays(DEFAULT_WINDOW_DAYS), today, DEFAULT_GROUPING, DEFAULT_MIN_BOOKINGS);
	}

	/**
	 * Whether a bucket belongs in this query's result. The in-memory adapter filters with this;
	 * the PostgreSQL adapter expresses the same predicate as SQL, so any change here has to be
	 * made in both places.
	 */
	public boolean matches(AncillaryBucket bucket) {
		if (bucket.bucketDate().isBefore(from) || bucket.bucketDate().isAfter(to)) {
			return false;
		}
		if (!routes.isEmpty() && !routes.contains(bucket.route())) {
			return false;
		}
		if (!productTypes.isEmpty() && !productTypes.contains(bucket.productType())) {
			return false;
		}
		return salesChannels.isEmpty() || salesChannels.contains(bucket.salesChannel());
	}
}
