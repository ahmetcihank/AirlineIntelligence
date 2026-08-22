package com.journey.airlinejourney.infrastructure.demo;

import java.time.Instant;

import com.journey.airlinejourney.domain.journeyevent.FlightContext;

/**
 * Configuration model describing one demo flight and how many journeys of each shape it should
 * produce. This is a demo/infrastructure support type, deliberately kept out of the core domain
 * model — it carries no domain behaviour and no invariants beyond simple data.
 *
 * @param scenarioName               human-readable label used only for logging
 * @param flightContext              flight the generated journeys belong to (must carry a flight
 *                                   number and departure date so a {@code flightKey} can be derived)
 * @param baseTime                   deterministic scenario baseline; all timestamps are offsets from this
 * @param successfulJourneys         number of {@link JourneyTemplate#SUCCESSFUL} journeys
 * @param paymentFrictionJourneys    number of {@link JourneyTemplate#PAYMENT_FRICTION} journeys
 * @param baggageAbandonmentJourneys number of {@link JourneyTemplate#BAGGAGE_ABANDONMENT} journeys
 * @param seatAbandonmentJourneys    number of {@link JourneyTemplate#SEAT_ABANDONMENT} journeys
 */
public record DemoScenario(
		String scenarioName,
		FlightContext flightContext,
		Instant baseTime,
		int successfulJourneys,
		int paymentFrictionJourneys,
		int baggageAbandonmentJourneys,
		int seatAbandonmentJourneys) {

	public int totalJourneys() {
		return successfulJourneys + paymentFrictionJourneys + baggageAbandonmentJourneys + seatAbandonmentJourneys;
	}

	public String flightNumber() {
		return flightContext.flightNumber();
	}
}
