package com.journey.airlinejourney.domain.flightinsight;

import java.util.List;
import java.util.UUID;

import com.journey.airlinejourney.domain.insight.JourneyInsight;
import com.journey.airlinejourney.domain.insight.JourneyInsightType;
import com.journey.airlinejourney.domain.journeyevent.FlightContext;
import com.journey.airlinejourney.domain.journeystate.PassengerJourneyState;

public class FlightRetailInsightAggregationService {

	private static final int PAYMENT_FRICTION_THRESHOLD = 3;
	private static final String PAYMENT_FRICTION_EXPLANATION =
			"Multiple passenger journeys on this flight show payment friction. "
					+ "Checkout conversion risk may be elevated for this flight.";

	public List<FlightRetailInsight> aggregate(PassengerJourneyState state,
			List<JourneyInsight> recentJourneyInsightsForFlight) {
		if (state == null) {
			throw new IllegalArgumentException("state cannot be null");
		}
		if (recentJourneyInsightsForFlight == null) {
			throw new IllegalArgumentException("recentJourneyInsightsForFlight cannot be null");
		}

		return state.getFlightContext()
				.map(flightContext -> aggregateForFlight(state, flightContext, recentJourneyInsightsForFlight))
				.orElse(List.of());
	}

	private List<FlightRetailInsight> aggregateForFlight(PassengerJourneyState state, FlightContext flightContext,
			List<JourneyInsight> recentJourneyInsightsForFlight) {
		if (flightContext.flightNumber() == null || flightContext.flightNumber().isBlank()
				|| flightContext.departureDate() == null) {
			return List.of();
		}
		String flightKey = flightContext.flightKey();
		if (flightKey == null || flightKey.isBlank()) {
			return List.of();
		}

		int affectedJourneyCount = (int) recentJourneyInsightsForFlight.stream()
				.filter(insight -> insight.type() == JourneyInsightType.PAYMENT_FRICTION)
				.filter(insight -> flightKey.equals(insight.flightKey()))
				.map(JourneyInsight::journeyId)
				.distinct()
				.count();
		if (affectedJourneyCount < PAYMENT_FRICTION_THRESHOLD) {
			return List.of();
		}

		return List.of(new FlightRetailInsight(
				UUID.randomUUID().toString(),
				flightKey,
				flightContext.flightNumber(),
				flightContext.origin(),
				flightContext.destination(),
				flightContext.departureDate(),
				FlightRetailInsightType.HIGH_PAYMENT_FRICTION_ON_FLIGHT,
				FlightRetailImpactType.CONVERSION_RISK,
				FlightRetailInsightSeverity.HIGH,
				affectedJourneyCount,
				state.getUpdatedAt(),
				PAYMENT_FRICTION_EXPLANATION));
	}
}
