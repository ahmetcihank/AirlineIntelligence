package com.journey.ancillary.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

import com.journey.airlinejourney.domain.journeyevent.ProductType;

import org.junit.jupiter.api.Test;

/**
 * The reason-to-action table.
 *
 * <p>This is the part a commercial reader will check, and the part where a wrong mapping is most
 * expensive: recommending a price review for a route whose offer is simply not being rendered
 * sends someone to discount a product nobody can see.
 */
class AncillaryActionPolicyTest {

	private final AncillaryActionPolicy policy = new AncillaryActionPolicy();

	@Test
	void aHiddenOfferAsksForTheOfferToBeSurfaced() {
		AncillaryActionPolicy.Recommendation recommendation =
				recommend(AncillaryOutcome.NOT_SHOWN, 0.70);

		assertEquals(AncillaryInsightType.ANCILLARY_VISIBILITY_GAP, recommendation.insightType());
		assertEquals(AncillaryActionType.SURFACE_ANCILLARY_OFFER, recommendation.actionType());
		assertTrue(recommendation.reason().contains("70%"), recommendation.reason());
		assertTrue(recommendation.reason().contains("never shown"), recommendation.reason());
	}

	@Test
	void anIgnoredOfferAsksForTheOfferToBeReviewed() {
		assertEquals(AncillaryActionType.REVIEW_ANCILLARY_OFFER,
				recommend(AncillaryOutcome.SHOWN_NOT_ADDED, 0.62).actionType());
	}

	@Test
	void aBagPickedUpAndPutBackAsksForThePriceToBeReviewedAndQuotesBothPrices() {
		AncillaryActionPolicy.Recommendation recommendation =
				recommend(AncillaryOutcome.ADDED_REMOVED, 0.62);

		assertEquals(AncillaryInsightType.ANCILLARY_PRICE_RESISTANCE, recommendation.insightType());
		assertEquals(AncillaryActionType.REVIEW_ANCILLARY_PRICE, recommendation.actionType());
		// Context, not proof: the sentence reports both prices and stops short of saying "cut it".
		assertTrue(recommendation.reason().contains("55.00"), recommendation.reason());
		assertTrue(recommendation.reason().contains("45.00"), recommendation.reason());
	}

	@Test
	void aBagDroppedAfterAFailedPaymentAsksForItToBeOfferedAgainLater() {
		assertEquals(AncillaryActionType.OFFER_ANCILLARY_POST_BOOKING,
				recommend(AncillaryOutcome.REMOVED_AFTER_PAY_FAIL, 0.58).actionType());
	}

	@Test
	void noSingleReasonAsksSomebodyToLook() {
		Map<AncillaryOutcome, BigDecimal> even = new EnumMap<>(AncillaryOutcome.class);
		even.put(AncillaryOutcome.ADDED_REMOVED, new BigDecimal("0.30"));
		even.put(AncillaryOutcome.SHOWN_NOT_ADDED, new BigDecimal("0.30"));
		even.put(AncillaryOutcome.NOT_SHOWN, new BigDecimal("0.25"));
		even.put(AncillaryOutcome.REMOVED_AFTER_PAY_FAIL, new BigDecimal("0.15"));

		AncillaryActionPolicy.Recommendation recommendation = policy.recommend(cell(null, even)).orElseThrow();

		assertEquals(AncillaryInsightType.ANCILLARY_LEAKAGE, recommendation.insightType());
		assertEquals(AncillaryActionType.INVESTIGATE_ANCILLARY_CELL, recommendation.actionType());
	}

	@Test
	void aCellWhoseMeasurementHasNotStartedRaisesNothing() {
		assertEquals(Optional.empty(), policy.recommend(cell(AncillaryOutcome.UNTRACKED, Map.of())),
				"this would be a finding about our own instrumentation, not about passengers");
	}

	@Test
	void aCellThatIsNotLeakingRaisesNothing() {
		LeakageCell healthy = new LeakageCell("IST-LHR", DtdBand.FOUR_SEVEN, ProductType.BAG,
				100, 100, 45, Optional.of(new BigDecimal("0.4500")), Optional.of(new BigDecimal("0.4400")),
				4, PeerGroupMode.ROUTE_META, false, 0, new BigDecimal("45.00"), new BigDecimal("45.00"),
				LeakageCell.PriceBasis.CELL, BigDecimal.ZERO, "EUR", Map.of(), BigDecimal.ZERO,
				AncillaryOutcome.SHOWN_NOT_ADDED, false);

		assertEquals(Optional.empty(), policy.recommend(healthy));
	}

	// --- Fixture ----------------------------------------------------------------------------------

	private AncillaryActionPolicy.Recommendation recommend(AncillaryOutcome dominant, double share) {
		Map<AncillaryOutcome, BigDecimal> breakdown = new EnumMap<>(AncillaryOutcome.class);
		breakdown.put(dominant, BigDecimal.valueOf(share));
		return policy.recommend(cell(dominant, breakdown)).orElseThrow();
	}

	private LeakageCell cell(AncillaryOutcome dominant, Map<AncillaryOutcome, BigDecimal> breakdown) {
		return new LeakageCell("IST-CDG", DtdBand.FOUR_SEVEN, ProductType.BAG,
				400, 380, 68, Optional.of(new BigDecimal("0.1800")), Optional.of(new BigDecimal("0.4500")),
				5, PeerGroupMode.ROUTE_META, false, 103, new BigDecimal("55.00"), new BigDecimal("45.00"),
				LeakageCell.PriceBasis.CELL, new BigDecimal("5665.00"), "EUR", breakdown,
				BigDecimal.ZERO, dominant, false);
	}
}
