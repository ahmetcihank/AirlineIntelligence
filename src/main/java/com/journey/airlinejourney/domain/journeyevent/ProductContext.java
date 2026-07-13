package com.journey.airlinejourney.domain.journeyevent;

import java.math.BigDecimal;

public record ProductContext(
		String productId,
		ProductType productType,
		String nameOrCode,
		BigDecimal price,
		String currency
) {
}
