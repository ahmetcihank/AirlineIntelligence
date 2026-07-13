package com.journey.airlinejourney.application;

import java.util.List;

import com.journey.airlinejourney.domain.action.SuggestedAction;
import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsight;
import com.journey.airlinejourney.domain.insight.JourneyInsight;
import com.journey.airlinejourney.domain.journeystate.PassengerJourneyState;
import com.journey.airlinejourney.domain.signal.JourneySignal;

public record JourneyEventProcessingResult(
		JourneyEventProcessingStatus status,
		PassengerJourneyState state,
		List<JourneySignal> signals,
		List<JourneyInsight> insights,
		List<FlightRetailInsight> flightRetailInsights,
		List<SuggestedAction> suggestedActions
) {

	public JourneyEventProcessingResult {
		if (status == null) {
			throw new IllegalArgumentException("status cannot be null");
		}
		signals = signals == null ? List.of() : List.copyOf(signals);
		insights = insights == null ? List.of() : List.copyOf(insights);
		flightRetailInsights = flightRetailInsights == null ? List.of() : List.copyOf(flightRetailInsights);
		suggestedActions = suggestedActions == null ? List.of() : List.copyOf(suggestedActions);
	}

	public static JourneyEventProcessingResult processed(PassengerJourneyState state, List<JourneySignal> signals,
			List<JourneyInsight> insights, List<SuggestedAction> suggestedActions) {
		return processed(state, signals, insights, List.of(), suggestedActions);
	}

	public static JourneyEventProcessingResult processed(PassengerJourneyState state, List<JourneySignal> signals,
			List<JourneyInsight> insights, List<FlightRetailInsight> flightRetailInsights,
			List<SuggestedAction> suggestedActions) {
		if (state == null) {
			throw new IllegalArgumentException("state cannot be null");
		}
		return new JourneyEventProcessingResult(JourneyEventProcessingStatus.PROCESSED, state, signals, insights,
				flightRetailInsights, suggestedActions);
	}

	public static JourneyEventProcessingResult skippedDuplicate(PassengerJourneyState state) {
		return new JourneyEventProcessingResult(JourneyEventProcessingStatus.SKIPPED_DUPLICATE, state, List.of(),
				List.of(), List.of(), List.of());
	}
}
