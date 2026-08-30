package com.journey.airlinejourney.domain.insight;

import java.util.List;

public interface JourneyInsightRepository {

	void save(JourneyInsight insight);

	List<JourneyInsight> findByFlightKey(String flightKey);

	/**
	 * Insights belonging to a single journey, ordered by {@code detectedAt} ascending. Note that
	 * insights without a flight key are never persisted (see {@link #save}), so they cannot be
	 * returned here either.
	 */
	List<JourneyInsight> findByJourneyId(String journeyId);

	long countByFlightKeyAndType(String flightKey, JourneyInsightType type);
}
