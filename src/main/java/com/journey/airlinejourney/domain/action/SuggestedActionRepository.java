package com.journey.airlinejourney.domain.action;

import java.util.List;

public interface SuggestedActionRepository {

	SuggestedAction save(SuggestedAction action);

	List<SuggestedAction> findByPassengerIdAndJourneyId(String passengerId, String journeyId);
}
