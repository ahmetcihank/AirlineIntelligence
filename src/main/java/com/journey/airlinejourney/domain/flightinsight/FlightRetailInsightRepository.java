package com.journey.airlinejourney.domain.flightinsight;

import java.util.List;

public interface FlightRetailInsightRepository {

	void save(FlightRetailInsight insight);

	List<FlightRetailInsight> findByFlightKey(String flightKey);
}
