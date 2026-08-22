package com.journey.airlinejourney.infrastructure.demo;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import com.journey.airlinejourney.domain.journeyevent.FlightContext;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Single place where the predefined demo flights and their journey mixes are declared. Keeping
 * scenario construction here (rather than spread across the generator) lets the numbers be tuned
 * without touching generation logic.
 */
@Component
@Profile("demo")
public class DemoScenarioFactory {

	// Fixed departure so the derived flightKey is stable across restarts.
	private static final LocalDate DEPARTURE = LocalDate.of(2026, 8, 15);

	public List<DemoScenario> createDefaultScenarios() {
		return List.of(
				healthyFlight(),
				paymentCrisis(),
				ancillaryRevenueLeakage());
	}

	/** TK1001 IST → LHR: mostly healthy retail behaviour; low flight-level risk. */
	private DemoScenario healthyFlight() {
		return new DemoScenario(
				"Healthy Flight",
				new FlightContext("TK1001", "IST", "LHR", DEPARTURE),
				Instant.parse("2026-08-08T06:00:00Z"),
				92, 3, 3, 2);
	}

	/** TK2002 IST → FRA: heavy payment friction; the pipeline should raise a flight-level insight. */
	private DemoScenario paymentCrisis() {
		return new DemoScenario(
				"Payment Crisis",
				new FlightContext("TK2002", "IST", "FRA", DEPARTURE),
				Instant.parse("2026-08-08T07:00:00Z"),
				85, 25, 5, 5);
	}

	/** TK3003 IST → AMS: widespread ancillary (baggage/seat) abandonment. */
	private DemoScenario ancillaryRevenueLeakage() {
		return new DemoScenario(
				"Ancillary Revenue Leakage",
				new FlightContext("TK3003", "IST", "AMS", DEPARTURE),
				Instant.parse("2026-08-08T08:00:00Z"),
				75, 5, 20, 10);
	}
}
