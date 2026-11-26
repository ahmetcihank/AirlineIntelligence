package com.journey.ancillary.api;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.journey.airlinejourney.domain.journeyevent.ProductType;
import com.journey.ancillary.domain.AttachRateCell;

/**
 * One cell of the attach-rate grid.
 *
 * <p>Absent rather than null is the contract for the optional fields: exactly one of
 * {@code dtd} / {@code dtdBand} is present depending on the requested grouping, and
 * {@code attachRate} is missing when the cell has no bookings — "not measurable" reads differently
 * from a rate of zero, and a client should not have to tell them apart by inspecting the
 * denominator.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AttachRateCellResponse(
		String route,
		Integer dtd,
		String dtdBand,
		ProductType productType,
		long bookings,
		long attachedBookings,
		BigDecimal attachRate,
		BigDecimal avgPrice,
		String currency,
		boolean lowSample) {

	public static AttachRateCellResponse from(AttachRateCell cell) {
		return new AttachRateCellResponse(
				cell.route(),
				cell.dtd(),
				cell.dtdBand() == null ? null : cell.dtdBand().label(),
				cell.productType(),
				cell.bookings(),
				cell.attachedBookings(),
				cell.attachRate().orElse(null),
				cell.avgPrice(),
				cell.currency(),
				cell.lowSample());
	}
}
