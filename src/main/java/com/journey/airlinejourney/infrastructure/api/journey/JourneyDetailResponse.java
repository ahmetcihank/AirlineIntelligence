package com.journey.airlinejourney.infrastructure.api.journey;

import java.util.List;
import java.util.Map;

import com.journey.airlinejourney.application.JourneyDetail;
import com.journey.airlinejourney.domain.journey.Journey;

/**
 * Body of {@code GET /journeys/{journeyId}}. The four collections are always present, empty when
 * nothing is persisted.
 *
 * <p>{@code ancillaryOutcomes} maps each product type to what became of it on this journey, which
 * is how an aggregate leakage claim can be checked against a single passenger. Empty for a journey
 * that never booked.
 */
public record JourneyDetailResponse(
		String journeyId,
		String passengerId,
		JourneyStateResponse state,
		JourneyContextResponse context,
		List<JourneyEventResponse> events,
		List<JourneySignalResponse> signals,
		List<JourneyInsightResponse> insights,
		List<SuggestedActionResponse> suggestedActions,
		Map<String, String> ancillaryOutcomes
) {

	public static JourneyDetailResponse from(JourneyDetail detail) {
		Journey journey = detail.journey();

		return new JourneyDetailResponse(
				journey.getJourneyId(),
				journey.getPassengerId(),
				JourneyStateResponse.from(journey),
				JourneyContextResponse.from(journey),
				detail.events().stream().map(JourneyEventResponse::from).toList(),
				detail.signals().stream().map(JourneySignalResponse::from).toList(),
				detail.insights().stream().map(JourneyInsightResponse::from).toList(),
				detail.suggestedActions().stream().map(SuggestedActionResponse::from).toList(),
				detail.ancillaryOutcomes()
		);
	}
}
