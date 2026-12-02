package com.journey.ancillary.domain;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;

import com.journey.airlinejourney.domain.journeyevent.ProductType;

/**
 * One route x DTD band x product cell, with what it is losing and why.
 *
 * @param expectedRate       peer median, empty when there were too few peers to take one
 * @param leakedBookings     how many more bookings would have bought at the peer rate, rounded;
 *                           the money figure is derived from this rounded count so the two always
 *                           agree when a reader multiplies them back
 * @param priceBasis         whether the money used this cell's own observed price or the peers';
 *                           a cell where nobody ever added the product has no price of its own,
 *                           and that is exactly the case worth the most attention
 * @param breakdown          how the eligible non-buyers split across the four reasons they can
 *                           have; sums to 1 when there are any
 * @param untrackedShare     bookings excluded for predating offer tracking, over all bookings.
 *                           Kept out of {@code breakdown} so that distribution stays a
 *                           distribution, but reported, because "we are not measuring here yet" is
 *                           a finding of its own
 * @param insufficientPeers  true when no baseline could be established; the cell is still returned
 *                           with its own numbers, it just makes no claim about being worse
 */
public record LeakageCell(
		String route,
		DtdBand dtdBand,
		ProductType productType,
		long bookings,
		long eligibleBookings,
		long attachedBookings,
		Optional<BigDecimal> attachRate,
		Optional<BigDecimal> expectedRate,
		int peerCount,
		PeerGroupMode peerGroupMode,
		boolean insufficientPeers,
		long leakedBookings,
		BigDecimal avgPrice,
		BigDecimal peerAvgPrice,
		PriceBasis priceBasis,
		BigDecimal leakedAmount,
		String currency,
		Map<AncillaryOutcome, BigDecimal> breakdown,
		BigDecimal untrackedShare,
		AncillaryOutcome dominantOutcome,
		boolean lowSample) {

	/** Share above which a single reason is called the explanation rather than one of several. */
	public static final double DOMINANCE_THRESHOLD = 0.5;

	public LeakageCell {
		breakdown = breakdown == null ? Map.of() : Map.copyOf(breakdown);
	}

	/** Which price the money figure was computed from. */
	public enum PriceBasis {
		/** The cell's own observed average — what these passengers were actually shown. */
		CELL,
		/** The peer median, because nobody in this cell ever added the product. */
		PEER_MEDIAN,
		/** No price anywhere; the gap is real but cannot be priced. */
		NONE
	}

	public boolean isLeaking() {
		return leakedAmount != null && leakedAmount.signum() > 0;
	}
}
