package com.journey.airlinejourney.domain.insight;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.journey.airlinejourney.domain.journeyevent.FlightContext;
import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;
import com.journey.airlinejourney.domain.journeystate.PassengerJourneyState;
import com.journey.airlinejourney.domain.signal.JourneySignal;
import com.journey.airlinejourney.domain.signal.JourneySignalType;

public class JourneyInsightDerivationService {

	public List<JourneyInsight> derive(PassengerJourneyState state, List<JourneySignal> signals,
			List<JourneyEvent> recentEvents) {
		if (state == null) {
			throw new IllegalArgumentException("state cannot be null");
		}
		if (signals == null) {
			throw new IllegalArgumentException("signals cannot be null");
		}
		if (recentEvents == null) {
			throw new IllegalArgumentException("recentEvents cannot be null");
		}

		return signals.stream()
				.map(signal -> derivePaymentFrictionInsight(state, signal))
				.flatMap(Optional::stream)
				.toList();
	}

	private Optional<JourneyInsight> derivePaymentFrictionInsight(PassengerJourneyState state, JourneySignal signal) {
		if (signal.signalType() != JourneySignalType.PAYMENT_FRICTION_DETECTED) {
			return Optional.empty();
		}
		FlightContext flightContext = state.getFlightContext().orElse(null);
		return Optional.of(new JourneyInsight(UUID.randomUUID().toString(), state.getPassengerId(),
				state.getJourneyId(), JourneyInsightType.PAYMENT_FRICTION, BusinessImpactType.CONVERSION_RISK,
				InsightSeverity.HIGH, signal.signalId(), signal.detectedAt(),
				"Passenger reached payment but failed before booking creation. This journey is at risk of abandonment.",
				flightContext != null ? flightContext.flightKey() : null,
				flightContext != null ? flightContext.flightNumber() : null,
				flightContext != null ? flightContext.origin() : null,
				flightContext != null ? flightContext.destination() : null,
				flightContext != null ? flightContext.departureDate() : null));
	}
}
