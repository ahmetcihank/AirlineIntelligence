package com.journey.ancillary.application;

import java.util.Map;

import com.journey.airlinejourney.domain.journeyevent.ProductType;

/**
 * The report's bottom line.
 *
 * @param bookings bookings in the window, counted once across the whole report. The bucket table
 *                 repeats a cell's booking count for every product type, so this is summed over
 *                 distinct cells rather than over rows — otherwise it would be inflated by the
 *                 number of product types.
 */
public record AttachRateTotals(long bookings, Map<ProductType, ProductTypeTotal> byProductType) {

	public AttachRateTotals {
		byProductType = byProductType == null ? Map.of() : Map.copyOf(byProductType);
	}
}
