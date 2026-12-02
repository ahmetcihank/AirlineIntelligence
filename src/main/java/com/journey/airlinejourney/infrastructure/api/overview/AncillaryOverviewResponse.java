package com.journey.airlinejourney.infrastructure.api.overview;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import com.journey.airlinejourney.spi.AncillarySummaryProvider.AncillarySummary;
import com.journey.airlinejourney.spi.AncillarySummaryProvider.TopInsight;

/**
 * The ancillary headline on the overview.
 *
 * <p>Only findings the last refresh judged confident enough appear here; the full list, caveats
 * and all, lives behind {@code GET /ancillary/leakage}.
 *
 * @param leakedAmount per currency, never summed across them
 */
public record AncillaryOverviewResponse(
		Map<String, BigDecimal> leakedAmount,
		List<TopInsightResponse> topInsights) {

	public static AncillaryOverviewResponse from(AncillarySummary summary) {
		return new AncillaryOverviewResponse(summary.leakedAmount(),
				summary.topInsights().stream().map(TopInsightResponse::from).toList());
	}

	public record TopInsightResponse(
			String route,
			String dtdBand,
			String productType,
			String insightType,
			BigDecimal leakedAmount,
			String currency,
			String dominantOutcome,
			String suggestedAction,
			String reason,
			String confidence) {

		static TopInsightResponse from(TopInsight insight) {
			return new TopInsightResponse(insight.route(), insight.dtdBand(), insight.productType(),
					insight.insightType(), insight.leakedAmount(), insight.currency(),
					insight.dominantOutcome(), insight.suggestedAction(), insight.reason(),
					insight.confidence());
		}
	}
}
