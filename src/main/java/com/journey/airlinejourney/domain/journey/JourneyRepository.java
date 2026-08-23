package com.journey.airlinejourney.domain.journey;

import java.util.Optional;

public interface JourneyRepository {

	Optional<Journey> findByJourneyId(String journeyId);

	Journey save(Journey journey);

	long count();
}
