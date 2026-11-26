package com.journey.ancillary.api;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.journey.ancillary.application.ProductTypeTotal;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ProductTypeTotalResponse(long attachedBookings, BigDecimal attachRate) {

	public static ProductTypeTotalResponse from(ProductTypeTotal total) {
		return new ProductTypeTotalResponse(total.attachedBookings(), total.attachRate().orElse(null));
	}
}
