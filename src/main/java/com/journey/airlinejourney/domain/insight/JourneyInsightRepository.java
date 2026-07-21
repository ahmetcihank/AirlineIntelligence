package com.journey.airlinejourney.domain.insight;

import java.util.List;

public interface JourneyInsightRepository {

	void save(JourneyInsight insight);

	List<JourneyInsight> findByFlightKey(String flightKey);

	long countByFlightKeyAndType(String flightKey, JourneyInsightType type);
}
