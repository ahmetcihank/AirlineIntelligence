package com.journey.airlinejourney.spi;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * The ancillary headline for the overview page: what is being lost, and the few findings worth
 * putting in front of someone who did not go looking for them.
 */
public interface AncillarySummaryProvider {

	AncillarySummary summarise();

	/**
	 * @param leakedAmount per currency. Currencies are never summed: one mixed number would be
	 *                     worse than no number at all.
	 */
	record AncillarySummary(Map<String, BigDecimal> leakedAmount, List<TopInsight> topInsights) {

		public AncillarySummary {
			leakedAmount = leakedAmount == null ? Map.of() : Map.copyOf(leakedAmount);
			topInsights = topInsights == null ? List.of() : List.copyOf(topInsights);
		}

		public static AncillarySummary empty() {
			return new AncillarySummary(Map.of(), List.of());
		}
	}

	record TopInsight(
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
	}
}
