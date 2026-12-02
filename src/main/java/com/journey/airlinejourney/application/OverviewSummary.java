package com.journey.airlinejourney.application;

import java.util.List;

import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsight;
import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;
import com.journey.airlinejourney.spi.AncillarySummaryProvider.AncillarySummary;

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
		List<JourneyEvent> recentJourneyActivity,
		AncillarySummary ancillary
) {

	public OverviewSummary(long activeJourneys, long paymentFriction, long checkoutAbandonments,
			long flightsAtRisk, List<FlightRetailInsight> recentFlightRisks,
			List<JourneyEvent> recentJourneyActivity) {
		this(activeJourneys, paymentFriction, checkoutAbandonments, flightsAtRisk, recentFlightRisks,
				recentJourneyActivity, AncillarySummary.empty());
	}

	public OverviewSummary {
		ancillary = ancillary == null ? AncillarySummary.empty() : ancillary;
	}
}
