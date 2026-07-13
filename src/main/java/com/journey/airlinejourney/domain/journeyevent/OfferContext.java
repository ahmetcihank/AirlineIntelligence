package com.journey.airlinejourney.domain.journeyevent;

import java.math.BigDecimal;
import java.util.Optional;

public record OfferContext(
		String offerId,
		Optional<String> fareFamily,
		Optional<String> cabin,
		BigDecimal totalPrice,
		String currency
) {
	public OfferContext {
		fareFamily = fareFamily == null ? Optional.empty() : fareFamily;
		cabin = cabin == null ? Optional.empty() : cabin;
	}
}
