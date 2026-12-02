package com.journey.airlinejourney.infrastructure.demo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.journey.airlinejourney.domain.journeyevent.FlightContext;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Single place where the demo flights and their journey mixes are declared.
 *
 * <p>The six flights are chosen so one dataset demonstrates everything the ancillary layer can
 * say. IST-CDG is the whole argument: the same route loses money in three different bands for
 * three different reasons, so an identical-looking shortfall produces three different
 * recommendations. The others exist to make that claim checkable — four comparable routes so a
 * median has something to stand on, one healthy route under unrelated payment stress so the two
 * failures cannot be confused, and one route too small to conclude anything from.
 */
@Component
@Profile("demo")
public class DemoScenarioFactory {

	// Fixed departure so the derived flightKey is stable across restarts.
	private static final LocalDate DEPARTURE = LocalDate.of(2026, 8, 15);

	private static final BigDecimal STANDARD_BAG_PRICE = new BigDecimal("45.00");

	/** The leaking route charges more for the same bag — the context a price finding reports. */
	private static final BigDecimal LEAKING_BAG_PRICE = new BigDecimal("55.00");

	private static final AncillaryProfile HEALTHY = AncillaryProfile.healthy(STANDARD_BAG_PRICE);

	public List<DemoScenario> createDefaultScenarios() {
		return List.of(
				healthyFlight(),
				paymentCrisis(),
				ancillaryRevenueLeakage(),
				lowSampleFlight(),
				peerFlight("TK5005", "IST", "FRA"),
				peerFlight("TK6006", "IST", "MAD"),
				peerFlight("TK7007", "IST", "VIE"));
	}

	/** TK1001 IST → LHR: a textbook attach curve; most non-buyers simply passed on the offer. */
	private DemoScenario healthyFlight() {
		return new DemoScenario("Healthy Flight",
				new FlightContext("TK1001", "IST", "LHR", DEPARTURE), HEALTHY,
				250, 6, 8, 6);
	}

	/**
	 * TK2002 IST → AMS: heavy payment friction at checkout, but a healthy bag curve. Payment
	 * trouble and ancillary leakage are different failures; this flight is the control that stops
	 * the demo from letting one be read as the other.
	 */
	private DemoScenario paymentCrisis() {
		return new DemoScenario("Payment Crisis",
				new FlightContext("TK2002", "IST", "AMS", DEPARTURE), HEALTHY,
				250, 40, 12, 8);
	}

	/**
	 * TK3003 IST → CDG: the demo's subject. Three bands, three reasons, one route.
	 *
	 * <ul>
	 *   <li>15-30 days — the offer is not being rendered, mostly on mobile. A placement bug.
	 *   <li>4-7 days — passengers add the bag and take it back off at 55 EUR against a peer 45.
	 *   <li>0-1 days — they want it, the payment fails, and the bag is what they drop to get
	 *       through checkout.
	 * </ul>
	 *
	 * Every other band tracks TK1001, so a flight-level average hides all three.
	 */
	private DemoScenario ancillaryRevenueLeakage() {
		AncillaryProfile leaking = HEALTHY
				.withBagPrice(LEAKING_BAG_PRICE)
				// bought .12 — of the .88 who did not, 70% were never shown the offer.
				.withBand(DemoDtdBand.FIFTEEN_THIRTY,
						new BagOutcomeMix(0.12, 0.05, 0.03, 0.18, 0.62))
				// bought .18 — of the .82 who did not, 62% added the bag and removed it.
				.withBand(DemoDtdBand.FOUR_SEVEN,
						new BagOutcomeMix(0.18, 0.51, 0.03, 0.20, 0.08))
				// bought .31 — of the .69 who did not, 58% dropped it after a payment failure.
				.withBand(DemoDtdBand.ZERO_ONE,
						new BagOutcomeMix(0.31, 0.07, 0.40, 0.18, 0.04));

		return new DemoScenario("Ancillary Revenue Leakage",
				new FlightContext("TK3003", "IST", "CDG", DEPARTURE), leaking,
				250, 10, 30, 15);
	}

	/**
	 * TK4004 SAW → FRA: a handful of bookings, and the only leisure route. It is what proves the
	 * API flags a thin sample and admits when a route has no comparable peers, instead of
	 * reporting a confident number drawn from a dozen journeys.
	 */
	private DemoScenario lowSampleFlight() {
		return new DemoScenario("Low Sample",
				new FlightContext("TK4004", "SAW", "FRA", DEPARTURE), HEALTHY,
				15, 2, 2, 1);
	}

	/**
	 * Ordinary routes whose only job is to exist. A median needs four comparable routes to stand
	 * on; without these the leaking route would have too few peers and the whole report would
	 * correctly refuse to draw a conclusion.
	 *
	 * <p>They are as large as the flights they are peers for, because a peer too thin to trust its
	 * own rate is excluded from the baseline — four peers on paper and one in practice is the
	 * failure this sizing exists to avoid.
	 *
	 * <p>There is one more of them than the minimum needs, and each is sized so its narrowest band
	 * still clears the sample threshold with room to spare. Both margins exist for the same
	 * reason: a peer that falls below the threshold is dropped from the baseline, and with no
	 * slack a single quiet band silently stops the leaking cell from being measured at all.
	 */
	private DemoScenario peerFlight(String flightNumber, String origin, String destination) {
		return new DemoScenario("Peer Route " + flightNumber,
				new FlightContext(flightNumber, origin, destination, DEPARTURE), HEALTHY,
				250, 8, 8, 5);
	}
}
