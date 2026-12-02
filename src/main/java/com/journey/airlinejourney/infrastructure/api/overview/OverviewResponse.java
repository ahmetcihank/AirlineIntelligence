package com.journey.airlinejourney.infrastructure.api.overview;

import java.util.List;

import com.journey.airlinejourney.application.OverviewSummary;

public record OverviewResponse(
		OverviewMetricsResponse metrics,
		List<RecentFlightRiskResponse> recentFlightRisks,
		List<RecentJourneyActivityResponse> recentJourneyActivity,
		AncillaryOverviewResponse ancillary
) {

	public static OverviewResponse from(OverviewSummary summary) {
		OverviewMetricsResponse metrics = new OverviewMetricsResponse(
				summary.activeJourneys(),
				summary.paymentFriction(),
				summary.checkoutAbandonments(),
				summary.flightsAtRisk()
		);

		List<RecentFlightRiskResponse> recentFlightRisks = summary.recentFlightRisks().stream()
				.map(RecentFlightRiskResponse::from)
				.toList();

		List<RecentJourneyActivityResponse> recentJourneyActivity = summary.recentJourneyActivity().stream()
				.map(RecentJourneyActivityResponse::from)
				.toList();

		return new OverviewResponse(metrics, recentFlightRisks, recentJourneyActivity,
				AncillaryOverviewResponse.from(summary.ancillary()));
	}
}
