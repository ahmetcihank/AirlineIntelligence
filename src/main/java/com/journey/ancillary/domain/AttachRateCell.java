package com.journey.ancillary.domain;

import java.math.BigDecimal;
import java.util.Optional;

import com.journey.airlinejourney.domain.journeyevent.ProductType;

/**
 * One aggregated cell of an attach-rate report: the buckets of a route, a DTD position and a
 * product type, collapsed across every channel and day in the window.
 *
 * <p>Exactly one of {@code dtd} / {@code dtdBand} is set, following the query's grouping.
 *
 * @param eligibleBookings the denominator: bookings minus fares that already included the product
 *                         and bookings older than offer tracking.
 * @param outcomes   why the non-buyers did not buy; always sums to {@code bookings}.
 * @param attachRate empty when the cell has no eligible bookings.
 * @param avgPrice   adds-weighted mean price, or null when nothing was added in the cell.
 * @param lowSample  true when {@code bookings} is under the query's threshold. A flag, not a
 *                   filter: the cell is still returned with its rate intact.
 */
public record AttachRateCell(
		String route,
		Integer dtd,
		DtdBand dtdBand,
		ProductType productType,
		long bookings,
		long eligibleBookings,
		long attachedBookings,
		OutcomeCounts outcomes,
		Optional<BigDecimal> attachRate,
		BigDecimal avgPrice,
		String currency,
		boolean lowSample
) {

	public AttachRateCell {
		attachRate = attachRate == null ? Optional.empty() : attachRate;
		outcomes = outcomes == null ? OutcomeCounts.EMPTY : outcomes;
	}
}
