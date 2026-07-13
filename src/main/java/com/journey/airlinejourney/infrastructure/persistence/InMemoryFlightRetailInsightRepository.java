package com.journey.airlinejourney.infrastructure.persistence;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsight;
import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsightRepository;

public class InMemoryFlightRetailInsightRepository implements FlightRetailInsightRepository {

	private final Map<String, List<FlightRetailInsight>> store = new ConcurrentHashMap<>();

	@Override
	public void save(FlightRetailInsight insight) {
		if (insight == null) {
			throw new IllegalArgumentException("insight cannot be null");
		}
		store.computeIfAbsent(insight.getFlightKey(), key -> new ArrayList<>()).add(insight);
	}

	@Override
	public List<FlightRetailInsight> findByFlightKey(String flightKey) {
		return store.getOrDefault(flightKey, List.of());
	}
}
