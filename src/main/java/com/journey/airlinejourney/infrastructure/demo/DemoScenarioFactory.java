package com.journey.airlinejourney.infrastructure.demo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.journey.airlinejourney.domain.journeyevent.FlightContext;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Single place where the predefined demo flights and their journey mixes are declared. Keeping
 * scenario construction here (rather than spread across the generator) lets the numbers be tuned
 * without touching generation logic.
 *
 * <p>The four flights are chosen so that one dataset demonstrates every behaviour the ancillary
 * read model has: a healthy attach curve, the same curve under unrelated payment friction, a
 * single band that collapses, and a route too small to draw conclusions from.
 */
@Component
@Profile("demo")
public class DemoScenarioFactory {

	// Fixed departure so the derived flightKey is stable across restarts.
	private static final LocalDate DEPARTURE = LocalDate.of(2026, 8, 15);

	private static final BigDecimal STANDARD_BAG_PRICE = new BigDecimal("45.00");

	/** The leaking route charges more for the same bag — the suspected cause, for a later analysis. */
	private static final BigDecimal LEAKING_BAG_PRICE = new BigDecimal("55.00");

	/**
	 * The reference curve: one booking in five takes a bag three months out, better than one in two
	 * on the day of departure. Every other flight is described as a deviation from this.
	 */
	private static final AncillaryProfile HEALTHY_ATTACH = AncillaryProfile.risingTowardsDeparture(
			STANDARD_BAG_PRICE, 0.20, 0.25, 0.32, 0.38, 0.45, 0.50, 0.55);

	public List<DemoScenario> createDefaultScenarios() {
		return List.of(
				healthyFlight(),
				paymentCrisis(),
				ancillaryRevenueLeakage(),
				lowSampleFlight());
	}

	/** TK1001 IST → LHR: mostly healthy retail behaviour and a textbook attach curve. */
	private DemoScenario healthyFlight() {
		return new DemoScenario(
				"Healthy Flight",
				new FlightContext("TK1001", "IST", "LHR", DEPARTURE),
				HEALTHY_ATTACH,
				160, 6, 8, 6);
	}

	/**
	 * TK2002 IST → AMS: heavy payment friction, but a healthy attach curve. Payment problems and
	 * ancillary leakage are different failures, and the demo should not let one be mistaken for the
	 * other — this flight is the control.
	 */
	private DemoScenario paymentCrisis() {
		return new DemoScenario(
				"Payment Crisis",
				new FlightContext("TK2002", "IST", "AMS", DEPARTURE),
				HEALTHY_ATTACH,
				120, 40, 12, 8);
	}

	/**
	 * TK3003 IST → CDG: bag attach collapses from 45% to 18% in the 4-7 day band only, while every
	 * other band tracks TK1001. A single-band dip at a higher price is exactly the shape a route
	 * median comparison is meant to catch and a flight-level average would hide.
	 */
	private DemoScenario ancillaryRevenueLeakage() {
		return new DemoScenario(
				"Ancillary Revenue Leakage",
				new FlightContext("TK3003", "IST", "CDG", DEPARTURE),
				HEALTHY_ATTACH.withBand(DemoDtdBand.FOUR_SEVEN, 0.18, LEAKING_BAG_PRICE),
				200, 10, 30, 15);
	}

	/**
	 * TK4004 SAW → FRA: a handful of bookings. Its cells fall under the default {@code minBookings}
	 * threshold, so it is what proves the API flags a thin sample instead of quietly reporting a
	 * rate computed from a dozen journeys.
	 */
	private DemoScenario lowSampleFlight() {
		return new DemoScenario(
				"Low Sample",
				new FlightContext("TK4004", "SAW", "FRA", DEPARTURE),
				HEALTHY_ATTACH,
				15, 2, 2, 1);
	}
}
