package com.journey.airlinejourney.infrastructure.persistence;

import java.util.ArrayList;
import java.util.Comparator;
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
		store.compute(insight.getFlightKey(), (key, existingList) -> {
			List<FlightRetailInsight> newList = existingList == null ? new ArrayList<>() : new ArrayList<>(existingList);
			newList.removeIf(i -> i.getInsightId().equals(insight.getInsightId()));
			newList.add(insight);
			return newList;
		});
	}

	@Override
	public List<FlightRetailInsight> findByFlightKey(String flightKey) {
		return store.getOrDefault(flightKey, List.of());
	}

	@Override
	public long countDistinctFlightKeys() {
		return store.entrySet().stream()
				.filter(entry -> !entry.getValue().isEmpty())
				.count();
	}

	@Override
	public List<FlightRetailInsight> findRecent(int limit) {
		if (limit <= 0) {
			return List.of();
		}
		return store.values().stream()
				.flatMap(List::stream)
				.sorted(Comparator.comparing(FlightRetailInsight::getDetectedAt).reversed()
						.thenComparing(Comparator.comparing(FlightRetailInsight::getInsightId).reversed()))
				.limit(limit)
				.toList();
	}
}
