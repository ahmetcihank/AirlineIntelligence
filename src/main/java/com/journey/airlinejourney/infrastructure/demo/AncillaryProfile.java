package com.journey.airlinejourney.infrastructure.demo;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.EnumMap;
import java.util.Map;

/**
 * How one demo flight sells ancillaries: how often a booking takes a bag at each point in the
 * booking curve, and what the passenger was charged.
 *
 * <p>This is what makes the demo dataset worth looking at. A flight whose bag attach climbs
 * steadily towards departure looks healthy; one that collapses in a single band looks like money
 * leaking, and the band it collapses in is the story the ancillary read model is supposed to
 * surface.
 *
 * @param bagAttachRateByBand probability that a booking in each band includes a bag
 * @param bagPrice            displayed bag price; a route that leaks revenue usually charges more
 *                            than its neighbours, which is the explanation a later leakage
 *                            analysis will be looking for
 */
public record AncillaryProfile(Map<DemoDtdBand, Double> bagAttachRateByBand, BigDecimal bagPrice) {

	/** Cheapest seat, sold far from departure. */
	private static final BigDecimal SEAT_PRICE_FLOOR = new BigDecimal("12.00");

	/** Dearest seat, sold on the day. */
	private static final BigDecimal SEAT_PRICE_CEILING = new BigDecimal("25.00");

	/** Beyond this the seat price has bottomed out. */
	private static final int SEAT_PRICE_HORIZON_DAYS = 60;

	public AncillaryProfile {
		if (bagAttachRateByBand == null || bagAttachRateByBand.isEmpty()) {
			throw new IllegalArgumentException("bagAttachRateByBand cannot be null or empty");
		}
		if (bagPrice == null) {
			throw new IllegalArgumentException("bagPrice cannot be null");
		}
		Map<DemoDtdBand, Double> copy = new EnumMap<>(DemoDtdBand.class);
		copy.putAll(bagAttachRateByBand);
		for (DemoDtdBand band : DemoDtdBand.values()) {
			if (!copy.containsKey(band)) {
				throw new IllegalArgumentException("No bag attach rate configured for band " + band);
			}
		}
		bagAttachRateByBand = Map.copyOf(copy);
	}

	public double bagAttachRate(int dtd) {
		return bagAttachRate(DemoDtdBand.of(dtd));
	}

	public double bagAttachRate(DemoDtdBand band) {
		return bagAttachRateByBand.get(band);
	}

	/**
	 * Seats get dearer as departure approaches, linearly between the floor and the ceiling. It
	 * gives the price columns something to vary over without inventing a second attach story.
	 */
	public BigDecimal seatPrice(int dtd) {
		int clamped = Math.max(0, Math.min(dtd, SEAT_PRICE_HORIZON_DAYS));
		BigDecimal towardsDeparture = BigDecimal.valueOf(SEAT_PRICE_HORIZON_DAYS - clamped)
				.divide(BigDecimal.valueOf(SEAT_PRICE_HORIZON_DAYS), 6, RoundingMode.HALF_UP);
		return SEAT_PRICE_FLOOR
				.add(SEAT_PRICE_CEILING.subtract(SEAT_PRICE_FLOOR).multiply(towardsDeparture))
				.setScale(2, RoundingMode.HALF_UP);
	}

	/** Builder for a profile that rises smoothly from far-out to last-minute. */
	public static AncillaryProfile risingTowardsDeparture(BigDecimal bagPrice,
			double sixtyOnePlus, double thirtyOneSixty, double fifteenThirty, double eightFourteen,
			double fourSeven, double twoThree, double zeroOne) {

		Map<DemoDtdBand, Double> rates = new EnumMap<>(DemoDtdBand.class);
		rates.put(DemoDtdBand.SIXTYONE_PLUS, sixtyOnePlus);
		rates.put(DemoDtdBand.THIRTYONE_SIXTY, thirtyOneSixty);
		rates.put(DemoDtdBand.FIFTEEN_THIRTY, fifteenThirty);
		rates.put(DemoDtdBand.EIGHT_FOURTEEN, eightFourteen);
		rates.put(DemoDtdBand.FOUR_SEVEN, fourSeven);
		rates.put(DemoDtdBand.TWO_THREE, twoThree);
		rates.put(DemoDtdBand.ZERO_ONE, zeroOne);
		return new AncillaryProfile(rates, bagPrice);
	}

	/** The same profile with one band replaced — how a leaking route is expressed. */
	public AncillaryProfile withBand(DemoDtdBand band, double rate, BigDecimal replacementBagPrice) {
		Map<DemoDtdBand, Double> rates = new EnumMap<>(DemoDtdBand.class);
		rates.putAll(bagAttachRateByBand);
		rates.put(band, rate);
		return new AncillaryProfile(rates, replacementBagPrice);
	}
}
