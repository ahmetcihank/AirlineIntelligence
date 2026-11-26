package com.journey.ancillary.domain;

/**
 * Days-to-departure bucket. The raw DTD is kept alongside the band on every row: raw DTD is what
 * analysis and modelling need, while the band is what a heat map or a route comparison can
 * actually be read at — a 0-90 axis of raw days is unreadable as a grid.
 */
public enum DtdBand {

	ZERO_ONE("0-1", 1),
	TWO_THREE("2-3", 3),
	FOUR_SEVEN("4-7", 7),
	EIGHT_FOURTEEN("8-14", 14),
	FIFTEEN_THIRTY("15-30", 30),
	THIRTYONE_SIXTY("31-60", 60),
	SIXTYONE_PLUS("61+", Integer.MAX_VALUE);

	private final String label;
	private final int inclusiveUpperBound;

	DtdBand(String label, int inclusiveUpperBound) {
		this.label = label;
		this.inclusiveUpperBound = inclusiveUpperBound;
	}

	/**
	 * Bands are closed upwards, so a negative DTD (a booking recorded after departure) falls into
	 * the nearest band rather than being dropped; it stays visible instead of silently vanishing.
	 */
	public static DtdBand of(int dtd) {
		for (DtdBand band : values()) {
			if (dtd <= band.inclusiveUpperBound) {
				return band;
			}
		}
		return SIXTYONE_PLUS;
	}

	public static DtdBand fromLabel(String label) {
		for (DtdBand band : values()) {
			if (band.label.equals(label)) {
				return band;
			}
		}
		throw new IllegalArgumentException("Unknown DTD band label: " + label);
	}

	public String label() {
		return label;
	}
}
