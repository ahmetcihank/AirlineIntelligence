package com.journey.ancillary.domain;

import java.math.BigDecimal;
import java.time.Instant;

import com.journey.airlinejourney.domain.journeyevent.ProductType;

/**
 * A finding about a route at a point in the booking curve, rather than about a passenger.
 *
 * <p>Deliberately separate from the journey-level insights: nobody can act on "this passenger did
 * not buy a bag", while "this route loses this much in this window, for this reason" is a decision
 * someone owns. There is no journey id here on purpose.
 *
 * <p>Rebuilt wholesale after each refresh and not versioned — "since when has this been true" is a
 * question for the sliding-window alarm, which keeps its own history.
 */
public record RouteAncillaryInsight(
		String insightId,
		String route,
		DtdBand dtdBand,
		ProductType productType,
		AncillaryInsightType insightType,
		BigDecimal leakedAmount,
		String currency,
		AncillaryOutcome dominantOutcome,
		AncillaryActionType suggestedAction,
		String reason,
		InsightConfidence confidence,
		Instant computedAt) {

	public static String idFor(String route, DtdBand dtdBand, ProductType productType) {
		return route + "::" + dtdBand.label() + "::" + productType.name();
	}
}
