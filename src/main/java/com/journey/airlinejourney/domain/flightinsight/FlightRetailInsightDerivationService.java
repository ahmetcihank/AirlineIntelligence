package com.journey.airlinejourney.domain.flightinsight;

import com.journey.airlinejourney.domain.insight.JourneyInsight;
import com.journey.airlinejourney.domain.insight.JourneyInsightType;
import com.journey.airlinejourney.domain.journeyevent.FlightContext;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class FlightRetailInsightDerivationService {

	static final int MINIMUM_AFFECTED_JOURNEYS = 3;

	private static final String PAYMENT_FRICTION_EXPLANATION =
			"Payment friction was detected across multiple passenger journeys on this flight.";

	private final Clock clock;

	public FlightRetailInsightDerivationService(Clock clock) {
		this.clock = clock;
	}

	public Optional<FlightRetailInsight> derive(FlightContext flightContext, List<JourneyInsight> recentJourneyInsights) {
		if (flightContext == null || recentJourneyInsights == null) {
			return Optional.empty();
		}

		String flightKey = flightContext.flightKey();
		if (flightKey == null || flightKey.isBlank()) {
			return Optional.empty();
		}

		long distinctAffectedJourneys = recentJourneyInsights.stream()
				.filter(i -> flightKey.equals(i.flightKey()))
				.filter(i -> i.type() == JourneyInsightType.PAYMENT_FRICTION)
				.map(JourneyInsight::journeyId)
				.distinct()
				.count();

		if (distinctAffectedJourneys < MINIMUM_AFFECTED_JOURNEYS) {
			return Optional.empty();
		}

		// Deterministic ID per flightKey + type ensures upsert-by-ID replaces the
		// previous insight rather than creating duplicates.
		String insightId = UUID.nameUUIDFromBytes(
				(flightKey + "#" + FlightRetailInsightType.HIGH_PAYMENT_FRICTION_ON_FLIGHT).getBytes()).toString();

		FlightRetailInsight insight = new FlightRetailInsight(
				insightId,
				flightKey,
				flightContext.flightNumber(),
				flightContext.origin(),
				flightContext.destination(),
				flightContext.departureDate(),
				FlightRetailInsightType.HIGH_PAYMENT_FRICTION_ON_FLIGHT,
				(int) distinctAffectedJourneys,
				Instant.now(clock),
				PAYMENT_FRICTION_EXPLANATION
		);

		return Optional.of(insight);
	}
}
