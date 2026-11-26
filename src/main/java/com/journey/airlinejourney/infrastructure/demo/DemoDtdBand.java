package com.journey.airlinejourney.infrastructure.demo;

/**
 * Days-to-departure bands used to shape the demo booking curve and the per-route attach profiles.
 *
 * <p>These are the same boundaries the ancillary read model bands on, restated here on purpose:
 * the ancillary module depends on this one, so depending back on its {@code DtdBand} would close a
 * cycle. {@code DemoSeedShapeTest} pins the two together from the outside by asserting the attach
 * rates the real calculator derives from this seed.
 */
public enum DemoDtdBand {

	ZERO_ONE(0, 1),
	TWO_THREE(2, 3),
	FOUR_SEVEN(4, 7),
	EIGHT_FOURTEEN(8, 14),
	FIFTEEN_THIRTY(15, 30),
	THIRTYONE_SIXTY(31, 60),
	/** Open-ended in the read model; the seed only generates as far as {@link #SIXTYONE_PLUS_MAX}. */
	SIXTYONE_PLUS(61, DemoDtdBand.SIXTYONE_PLUS_MAX);

	/** How far back the seed actually reaches. Keeps the generated window finite and predictable. */
	public static final int SIXTYONE_PLUS_MAX = 75;

	private final int lowerBound;
	private final int upperBound;

	DemoDtdBand(int lowerBound, int upperBound) {
		this.lowerBound = lowerBound;
		this.upperBound = upperBound;
	}

	public static DemoDtdBand of(int dtd) {
		for (DemoDtdBand band : values()) {
			if (dtd <= band.upperBound) {
				return band;
			}
		}
		return SIXTYONE_PLUS;
	}

	public int lowerBound() {
		return lowerBound;
	}

	public int upperBound() {
		return upperBound;
	}

	public int width() {
		return upperBound - lowerBound + 1;
	}
}
