package com.journey.airlinejourney.domain.flightinsight;

import java.util.List;

public interface FlightRetailInsightRepository {

	void save(FlightRetailInsight insight);

	List<FlightRetailInsight> findByFlightKey(String flightKey);

	long countDistinctFlightKeys();

	List<FlightRetailInsight> findRecent(int limit);
}
