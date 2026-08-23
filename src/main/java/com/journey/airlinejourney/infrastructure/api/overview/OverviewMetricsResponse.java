package com.journey.airlinejourney.infrastructure.api.overview;

public record OverviewMetricsResponse(
		long activeJourneys,
		long paymentFriction,
		long checkoutAbandonments,
		long flightsAtRisk
) {
}
