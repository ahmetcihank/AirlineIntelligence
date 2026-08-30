package com.journey.airlinejourney.domain.journey;

import java.util.List;
import java.util.Optional;

public interface JourneyRepository {

	Optional<Journey> findByJourneyId(String journeyId);

	/**
	 * All persisted journeys, most recently updated first, with {@code journeyId} ascending as a
	 * deterministic tie-breaker for equal timestamps. Reads journey state only — no event history,
	 * signals, insights or suggested actions are loaded.
	 */
	List<Journey> findAllOrderedByUpdatedAtDesc();

	Journey save(Journey journey);

	long count();
}
