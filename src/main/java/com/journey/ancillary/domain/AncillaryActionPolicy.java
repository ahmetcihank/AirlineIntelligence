package com.journey.ancillary.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Turns the dominant reason for a leak into a diagnosis and something to do about it.
 *
 * <p>Written as a table rather than as code branching on an enum, because this is the part the
 * commercial team is most likely to want to read and argue with, and a table can be read by
 * someone who does not read Java. Adding a reason means adding a row.
 *
 * <p>Every action is a suggestion addressed to a person. Nothing here changes a price or a
 * placement: the data says where to look, not what the answer is.
 */
public class AncillaryActionPolicy {

	private static final List<Rule> RULES = List.of(
			new Rule(AncillaryOutcome.NOT_SHOWN,
					AncillaryInsightType.ANCILLARY_VISIBILITY_GAP,
					AncillaryActionType.SURFACE_ANCILLARY_OFFER),
			new Rule(AncillaryOutcome.SHOWN_NOT_ADDED,
					AncillaryInsightType.ANCILLARY_LOW_INTEREST,
					AncillaryActionType.REVIEW_ANCILLARY_OFFER),
			new Rule(AncillaryOutcome.ADDED_REMOVED,
					AncillaryInsightType.ANCILLARY_PRICE_RESISTANCE,
					AncillaryActionType.REVIEW_ANCILLARY_PRICE),
			new Rule(AncillaryOutcome.REMOVED_AFTER_PAY_FAIL,
					AncillaryInsightType.ANCILLARY_PAYMENT_DROP,
					AncillaryActionType.OFFER_ANCILLARY_POST_BOOKING));

	/**
	 * @return empty when the cell should raise nothing: either measurement has not started here,
	 *         or there is no leak to explain
	 */
	public Optional<Recommendation> recommend(LeakageCell cell) {
		if (cell == null || !cell.isLeaking()) {
			return Optional.empty();
		}
		// Measurement has not started on this cell, so any explanation would be about our own
		// instrumentation rather than about the passengers.
		if (cell.dominantOutcome() == AncillaryOutcome.UNTRACKED) {
			return Optional.empty();
		}

		String product = cell.productType().name().toLowerCase(java.util.Locale.ROOT);
		String prefix = cell.route() + " " + cell.dtdBand().label() + " days";

		for (Rule rule : RULES) {
			if (cell.dominantOutcome() == rule.outcome()) {
				return Optional.of(new Recommendation(rule.insightType(), rule.actionType(),
						reason(rule, cell, prefix, product)));
			}
		}

		return Optional.of(new Recommendation(AncillaryInsightType.ANCILLARY_LEAKAGE,
				AncillaryActionType.INVESTIGATE_ANCILLARY_CELL,
				prefix + ": no single reason dominates; breakdown " + breakdown(cell)));
	}

	private String reason(Rule rule, LeakageCell cell, String prefix, String product) {
		int percent = percent(cell.breakdown().get(rule.outcome()));
		return switch (rule.outcome()) {
			case NOT_SHOWN -> prefix + ": " + percent + "% of non-buyers were never shown the "
					+ product + " offer";
			case SHOWN_NOT_ADDED -> prefix + ": " + percent + "% saw the " + product
					+ " offer and did not add it; price or presentation";
			case ADDED_REMOVED -> prefix + ": " + percent + "% added the " + product
					+ " and removed it again; average price " + price(cell.avgPrice())
					+ ", peer average " + price(cell.peerAvgPrice());
			case REMOVED_AFTER_PAY_FAIL -> prefix + ": " + percent + "% dropped the " + product
					+ " after a payment failure; offer it again after booking";
			default -> prefix + ": " + percent + "% " + rule.outcome();
		};
	}

	private String breakdown(LeakageCell cell) {
		Map<String, String> shares = new LinkedHashMap<>();
		cell.breakdown().forEach((outcome, share) -> shares.put(outcome.name(), percent(share) + "%"));
		return shares.toString();
	}

	private int percent(BigDecimal share) {
		return share == null ? 0 : share.multiply(BigDecimal.valueOf(100))
				.setScale(0, RoundingMode.HALF_UP).intValue();
	}

	private String price(BigDecimal value) {
		return value == null ? "unknown" : value.setScale(2, RoundingMode.HALF_UP).toPlainString();
	}

	private record Rule(AncillaryOutcome outcome, AncillaryInsightType insightType,
			AncillaryActionType actionType) {
	}

	public record Recommendation(AncillaryInsightType insightType, AncillaryActionType actionType,
			String reason) {
	}
}
