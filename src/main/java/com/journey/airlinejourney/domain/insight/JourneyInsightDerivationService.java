package com.journey.airlinejourney.domain.insight;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.journey.airlinejourney.domain.journey.Journey;
import com.journey.airlinejourney.domain.journeyevent.FlightContext;
import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;
import com.journey.airlinejourney.domain.signal.JourneySignal;
import com.journey.airlinejourney.domain.signal.JourneySignalType;

public class JourneyInsightDerivationService {

	public List<JourneyInsight> derive(Journey journey, List<JourneySignal> signals,
			List<JourneyEvent> recentEvents) {
		if (journey == null) {
			throw new IllegalArgumentException("journey cannot be null");
		}
		if (signals == null) {
			throw new IllegalArgumentException("signals cannot be null");
		}
		if (recentEvents == null) {
			throw new IllegalArgumentException("recentEvents cannot be null");
		}

		return signals.stream()
				.map(signal -> derivePaymentFrictionInsight(journey, signal))
				.flatMap(Optional::stream)
				.toList();
	}

	private Optional<JourneyInsight> derivePaymentFrictionInsight(Journey journey, JourneySignal signal) {
		if (signal.signalType() != JourneySignalType.PAYMENT_FRICTION_DETECTED) {
			return Optional.empty();
		}
		FlightContext flightContext = journey.getFlightContext().orElse(null);
		return Optional.of(new JourneyInsight(UUID.randomUUID().toString(), journey.getPassengerId(),
				journey.getJourneyId(), JourneyInsightType.PAYMENT_FRICTION, BusinessImpactType.CONVERSION_RISK,
				InsightSeverity.HIGH, signal.signalId(), signal.detectedAt(),
				"Passenger reached payment but failed before booking creation. This journey is at risk of abandonment.",
				flightContext != null ? flightContext.flightKey() : null,
				flightContext != null ? flightContext.flightNumber() : null,
				flightContext != null ? flightContext.origin() : null,
				flightContext != null ? flightContext.destination() : null,
				flightContext != null ? flightContext.departureDate() : null));
	}
}
