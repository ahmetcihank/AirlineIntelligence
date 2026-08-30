package com.journey.airlinejourney.infrastructure.api.journey;

import java.util.List;

import com.journey.airlinejourney.application.JourneyDetail;
import com.journey.airlinejourney.domain.journey.Journey;

/**
 * Body of {@code GET /journeys/{journeyId}}. The four collections are always present, empty when
 * nothing is persisted.
 */
public record JourneyDetailResponse(
		String journeyId,
		String passengerId,
		JourneyStateResponse state,
		JourneyContextResponse context,
		List<JourneyEventResponse> events,
		List<JourneySignalResponse> signals,
		List<JourneyInsightResponse> insights,
		List<SuggestedActionResponse> suggestedActions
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
				detail.suggestedActions().stream().map(SuggestedActionResponse::from).toList()
		);
	}
}
