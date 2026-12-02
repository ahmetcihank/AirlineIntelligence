package com.journey.airlinejourney.infrastructure.demo;

import java.util.Random;

/**
 * Draws how many days before departure a demo journey happens.
 *
 * <p>Weighted towards the fortnight before departure, the way real airline bookings are: a flat
 * spread over the whole window would give every DTD band the same volume and make the attach-rate
 * grid look like noise rather than a curve.
 *
 * <p>Deterministic for a given {@link Random}, which is what keeps the whole seed reproducible.
 */
final class BookingCurve {

	/**
	 * Relative weight of each band, in {@link DemoDtdBand} order. They are per-band totals, not
	 * per-day rates: the narrow bands near departure are deliberately as heavy as the wide ones
	 * far out.
	 *
	 * <p>The near bands also carry enough volume for a peer median to stand on. A realistic curve
	 * that leaves four of the seven bands below the sample threshold would be a demo in which the
	 * system mostly declines to conclude anything — true to life, useless to look at.
	 */
	private static final int[] BAND_WEIGHTS = {15, 13, 24, 19, 15, 10, 4};

	private static final int TOTAL_WEIGHT = 100;

	private BookingCurve() {
	}

	static int drawDaysToDeparture(Random random) {
		int roll = random.nextInt(TOTAL_WEIGHT);
		int cumulative = 0;
		for (int i = 0; i < BAND_WEIGHTS.length; i++) {
			cumulative += BAND_WEIGHTS[i];
			if (roll < cumulative) {
				DemoDtdBand band = DemoDtdBand.values()[i];
				return band.lowerBound() + random.nextInt(band.width());
			}
		}
		// Unreachable while the weights sum to TOTAL_WEIGHT; falling back keeps it total anyway.
		DemoDtdBand last = DemoDtdBand.SIXTYONE_PLUS;
		return last.lowerBound() + random.nextInt(last.width());
	}

	static int totalWeight() {
		int total = 0;
		for (int weight : BAND_WEIGHTS) {
			total += weight;
		}
		return total;
	}

	static int weightOf(DemoDtdBand band) {
		return BAND_WEIGHTS[band.ordinal()];
	}
}
