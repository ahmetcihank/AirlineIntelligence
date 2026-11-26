package com.journey.ancillary.api;

import java.util.LinkedHashMap;
import java.util.Map;

import com.journey.ancillary.application.AttachRateTotals;

public record AttachRateTotalsResponse(long bookings, Map<String, ProductTypeTotalResponse> byProductType) {

	public static AttachRateTotalsResponse from(AttachRateTotals totals) {
		Map<String, ProductTypeTotalResponse> byProductType = new LinkedHashMap<>();
		totals.byProductType().forEach((productType, total) ->
				byProductType.put(productType.name(), ProductTypeTotalResponse.from(total)));
		return new AttachRateTotalsResponse(totals.bookings(), byProductType);
	}
}
