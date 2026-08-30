package com.journey.airlinejourney.application;

import java.time.Instant;

import com.journey.airlinejourney.domain.journey.Journey;
import com.journey.airlinejourney.domain.journey.JourneyStage;
import com.journey.airlinejourney.domain.journeyevent.FlightContext;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventType;

/**
 * Application-layer read model for one row of the Journeys list screen. Carries only fields already
 * persisted on the {@link Journey} aggregate; no event history, signals, insights or suggested
 * actions are loaded for a summary. The delivery tier maps this to the HTTP response DTO, so this
 * type deliberately depends only on domain types — never on REST DTOs.
 *
 * <p>{@code lastEventType} is {@code null} for a journey that has not applied an event yet, and
 * {@code flightKey} is {@code null} whenever the flight number or departure date is unknown (see
 * {@link FlightContext#flightKey()}). Formatting the flight key from two persisted columns is not
 * domain derivation.
 */
public record JourneySummary(
		String journeyId,
		String passengerId,
		JourneyStage journeyStage,
		JourneyEventType lastEventType,
		String flightKey,
		Instant lastUpdatedAt
) {

	public static JourneySummary from(Journey journey) {
		if (journey == null) {
			throw new IllegalArgumentException("journey cannot be null");
		}
		return new JourneySummary(
				journey.getJourneyId(),
				journey.getPassengerId(),
				journey.getCurrentStage(),
				journey.getLastEventType(),
				journey.getFlightContext().map(FlightContext::flightKey).orElse(null),
				journey.getUpdatedAt());
	}
}
