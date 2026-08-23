package com.journey.airlinejourney.application;

import java.util.List;

import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsight;
import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;

/**
 * Application-layer read model for the Overview page. Composes already-persisted domain data
 * (counts plus recent domain objects) with no derivation. The delivery tier maps this to the
 * HTTP response DTOs, so this type deliberately depends only on domain types — never on REST DTOs.
 */
public record OverviewSummary(
		long activeJourneys,
		long paymentFriction,
		long checkoutAbandonments,
		long flightsAtRisk,
		List<FlightRetailInsight> recentFlightRisks,
		List<JourneyEvent> recentJourneyActivity
) {
}
