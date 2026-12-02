package com.journey.airlinejourney.infrastructure.demo;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.EnumMap;
import java.util.Map;

/**
 * How one demo flight sells bags: for each point in the booking curve, who buys and what the rest
 * did instead, and what the bag costs.
 *
 * <p>This is what makes the demo dataset worth looking at. Three flights can show the same
 * shortfall for three different reasons, and the whole outcome layer exists to tell them apart —
 * a dataset that only varied the attach rate could not demonstrate that at all.
 *
 * @param bagPrice a route that leaks usually charges more than its neighbours, which is the
 *                 context a price-resistance finding reports alongside the gap
 */
public record AncillaryProfile(Map<DemoDtdBand, BagOutcomeMix> bagOutcomeByBand, BigDecimal bagPrice) {

	private static final BigDecimal SEAT_PRICE_FLOOR = new BigDecimal("12.00");
	private static final BigDecimal SEAT_PRICE_CEILING = new BigDecimal("25.00");
	private static final int SEAT_PRICE_HORIZON_DAYS = 60;

	public AncillaryProfile {
		if (bagOutcomeByBand == null || bagOutcomeByBand.isEmpty()) {
			throw new IllegalArgumentException("bagOutcomeByBand cannot be null or empty");
		}
		if (bagPrice == null) {
			throw new IllegalArgumentException("bagPrice cannot be null");
		}
		Map<DemoDtdBand, BagOutcomeMix> copy = new EnumMap<>(DemoDtdBand.class);
		copy.putAll(bagOutcomeByBand);
		for (DemoDtdBand band : DemoDtdBand.values()) {
			if (!copy.containsKey(band)) {
				throw new IllegalArgumentException("No outcome mix configured for band " + band);
			}
		}
		bagOutcomeByBand = Map.copyOf(copy);
	}

	public BagOutcomeMix outcomeMix(DemoDtdBand band) {
		return bagOutcomeByBand.get(band);
	}

	public double bagAttachRate(DemoDtdBand band) {
		return outcomeMix(band).bought();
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

	/**
	 * The reference curve: bag attach climbing steadily towards departure, with most of the rest
	 * having seen the offer and passed on it. Every other flight is described as a deviation.
	 */
	public static AncillaryProfile healthy(BigDecimal bagPrice) {
		Map<DemoDtdBand, BagOutcomeMix> mix = new EnumMap<>(DemoDtdBand.class);
		mix.put(DemoDtdBand.SIXTYONE_PLUS,   new BagOutcomeMix(0.20, 0.08, 0.02, 0.62, 0.08));
		mix.put(DemoDtdBand.THIRTYONE_SIXTY, new BagOutcomeMix(0.25, 0.09, 0.02, 0.57, 0.07));
		mix.put(DemoDtdBand.FIFTEEN_THIRTY,  new BagOutcomeMix(0.32, 0.09, 0.03, 0.50, 0.06));
		mix.put(DemoDtdBand.EIGHT_FOURTEEN,  new BagOutcomeMix(0.38, 0.10, 0.03, 0.43, 0.06));
		mix.put(DemoDtdBand.FOUR_SEVEN,      new BagOutcomeMix(0.45, 0.10, 0.03, 0.37, 0.05));
		mix.put(DemoDtdBand.TWO_THREE,       new BagOutcomeMix(0.50, 0.09, 0.03, 0.33, 0.05));
		mix.put(DemoDtdBand.ZERO_ONE,        new BagOutcomeMix(0.55, 0.08, 0.03, 0.30, 0.04));
		return new AncillaryProfile(mix, bagPrice);
	}

	/** The same profile with one band replaced — how a single leaking band is expressed. */
	public AncillaryProfile withBand(DemoDtdBand band, BagOutcomeMix mix) {
		Map<DemoDtdBand, BagOutcomeMix> replaced = new EnumMap<>(DemoDtdBand.class);
		replaced.putAll(bagOutcomeByBand);
		replaced.put(band, mix);
		return new AncillaryProfile(replaced, bagPrice);
	}

	public AncillaryProfile withBagPrice(BigDecimal price) {
		return new AncillaryProfile(bagOutcomeByBand, price);
	}
}
