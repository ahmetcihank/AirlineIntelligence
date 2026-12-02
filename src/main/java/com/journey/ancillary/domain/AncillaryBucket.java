package com.journey.ancillary.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Optional;

import com.journey.airlinejourney.domain.journeyevent.ProductType;
import com.journey.airlinejourney.domain.journeyevent.SalesChannel;

/**
 * One row of the ancillary bucket: a single
 * {@code route x dtd x day x productType x salesChannel} cell.
 *
 * <p>Attach is counted in <em>bookings</em>, not units: a booking with two bags is one attach. The
 * unit count is carried separately in {@link #attachedUnits()} and the rate is never derived from
 * it, because "how many passengers bought a bag" and "how many bags were sold" are different
 * questions and only the first one is an attach rate.
 *
 * <p>The raw {@code dtd} is kept next to its {@link DtdBand}: the raw value is what analysis and
 * modelling need, the band is what a grid can actually be read at.
 *
 * @param searches  FLIGHT_SEARCHED count for the row's grain. It does not vary by product type, so
 *                  it repeats across the product rows of one grain and must be collapsed onto
 *                  {@code (route, dtd, bucketDate, salesChannel)} before being totalled.
 * @param bookings  booking count for the row's grain; repeated per product type in the same way.
 *                  It is the denominator of nothing — see {@link #eligibleBookings()}.
 * @param outcomes  why each booking did or did not take this product; always sums to
 *                  {@code bookings}
 * @param avgPrice  mean displayed price across this cell's add events, or null when it has none
 */
public record AncillaryBucket(
		String route,
		int dtd,
		DtdBand dtdBand,
		LocalDate bucketDate,
		ProductType productType,
		SalesChannel salesChannel,
		long searches,
		long bookings,
		long attachedBookings,
		long attachedUnits,
		OutcomeCounts outcomes,
		long basketAdds,
		long basketRemoves,
		BigDecimal avgPrice,
		String currency
) {

	/** Reported precision of an attach rate. Four places keep a 0.01% move visible. */
	public static final int ATTACH_RATE_SCALE = 4;

	public AncillaryBucket {
		if (route == null || route.isBlank()) {
			throw new IllegalArgumentException("route cannot be null or blank");
		}
		if (bucketDate == null) {
			throw new IllegalArgumentException("bucketDate cannot be null");
		}
		if (productType == null) {
			throw new IllegalArgumentException("productType cannot be null");
		}
		if (salesChannel == null) {
			throw new IllegalArgumentException("salesChannel cannot be null");
		}
		dtdBand = dtdBand == null ? DtdBand.of(dtd) : dtdBand;
		outcomes = outcomes == null ? OutcomeCounts.EMPTY : outcomes;
	}

	/**
	 * Bookings that could actually have bought this product: everything except fares that already
	 * included it and bookings older than offer tracking.
	 *
	 * <p>This, not {@code bookings}, is the denominator of every rate and every leakage figure. A
	 * route selling bag-inclusive fares has fewer bags to sell, not a worse attach rate, and a
	 * booking from before the offer was measured cannot be judged at all. Dividing by
	 * {@code bookings} would turn both into invented leakage.
	 */
	public long eligibleBookings() {
		return bookings - outcomes.includedInFare() - outcomes.untracked();
	}

	/**
	 * Attach rate for an arbitrary numerator and denominator, so that a cell, a roll-up and a
	 * grand total all round the same way.
	 *
	 * @return empty when the denominator is zero. An undefined rate is reported as absent rather
	 *         than as zero: zero is a real and very different answer.
	 */
	public static Optional<BigDecimal> attachRate(long attachedBookings, long eligibleBookings) {
		if (eligibleBookings <= 0) {
			return Optional.empty();
		}
		return Optional.of(BigDecimal.valueOf(attachedBookings)
				.divide(BigDecimal.valueOf(eligibleBookings), ATTACH_RATE_SCALE, RoundingMode.HALF_UP));
	}

	public Optional<BigDecimal> attachRate() {
		return attachRate(attachedBookings, eligibleBookings());
	}
}
