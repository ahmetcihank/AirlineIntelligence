package com.journey.ancillary.api;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.journey.airlinejourney.domain.journeyevent.ProductType;
import com.journey.ancillary.domain.AncillaryOutcome;
import com.journey.ancillary.domain.LeakageCell;

/**
 * One cell of the leakage report: what it loses, and the reason that best explains it.
 *
 * <p>{@code expectedRate} and {@code dominantOutcome} are absent rather than null when they could
 * not be established — too few peers to take a median, or no single reason above half. A missing
 * field says "no claim made"; a null would invite a client to render it as zero.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record LeakageCellResponse(
		String route,
		String dtdBand,
		ProductType productType,
		long bookings,
		long eligibleBookings,
		long attachedBookings,
		BigDecimal attachRate,
		BigDecimal expectedRate,
		int peerCount,
		String peerGroup,
		Boolean insufficientPeers,
		long leakedBookings,
		BigDecimal avgPrice,
		BigDecimal peerAvgPrice,
		String priceBasis,
		BigDecimal leakedAmount,
		String currency,
		Map<String, BigDecimal> breakdown,
		BigDecimal untrackedShare,
		String dominantOutcome,
		InsightResponse insight,
		SuggestedActionResponse suggestedAction,
		Boolean lowSample) {

	public static LeakageCellResponse from(LeakageCell cell, InsightResponse insight,
			SuggestedActionResponse suggestedAction) {

		Map<String, BigDecimal> breakdown = new LinkedHashMap<>();
		cell.breakdown().forEach((outcome, share) -> breakdown.put(camel(outcome), share));

		return new LeakageCellResponse(
				cell.route(),
				cell.dtdBand().label(),
				cell.productType(),
				cell.bookings(),
				cell.eligibleBookings(),
				cell.attachedBookings(),
				cell.attachRate().orElse(null),
				cell.expectedRate().orElse(null),
				cell.peerCount(),
				cell.peerGroupMode().name(),
				cell.insufficientPeers() ? Boolean.TRUE : null,
				cell.leakedBookings(),
				cell.avgPrice(),
				cell.peerAvgPrice(),
				cell.priceBasis().name(),
				cell.leakedAmount(),
				cell.currency(),
				breakdown,
				cell.untrackedShare(),
				cell.dominantOutcome() == null ? "MIXED" : cell.dominantOutcome().name(),
				insight,
				suggestedAction,
				cell.lowSample() ? Boolean.TRUE : null);
	}

	/** {@code ADDED_REMOVED} reads as {@code addedRemoved} in JSON, like every other field. */
	private static String camel(AncillaryOutcome outcome) {
		String[] parts = outcome.name().toLowerCase(java.util.Locale.ROOT).split("_");
		StringBuilder builder = new StringBuilder(parts[0]);
		for (int i = 1; i < parts.length; i++) {
			builder.append(Character.toUpperCase(parts[i].charAt(0))).append(parts[i].substring(1));
		}
		return builder.toString();
	}
}
