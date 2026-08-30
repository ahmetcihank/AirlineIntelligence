package com.journey.airlinejourney.infrastructure.persistence;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.journey.airlinejourney.domain.insight.JourneyInsight;
import com.journey.airlinejourney.domain.insight.JourneyInsightRepository;

public class InMemoryJourneyInsightRepository implements JourneyInsightRepository {

	private final Map<String, List<JourneyInsight>> insightsByFlightKey = new ConcurrentHashMap<>();

	@Override
	public void save(JourneyInsight insight) {
		if (insight == null) {
			throw new IllegalArgumentException("insight cannot be null");
		}
		if (insight.flightKey() == null || insight.flightKey().isBlank()) {
			return;
		}
		insightsByFlightKey.compute(insight.flightKey(), (flightKey, insights) -> {
			List<JourneyInsight> updatedInsights = insights == null ? new ArrayList<>() : new ArrayList<>(insights);
			updatedInsights.add(insight);
			return List.copyOf(updatedInsights);
		});
	}

	@Override
	public List<JourneyInsight> findByFlightKey(String flightKey) {
		if (flightKey == null || flightKey.isBlank()) {
			return List.of();
		}
		return insightsByFlightKey.getOrDefault(flightKey, List.of());
	}

	@Override
	public List<JourneyInsight> findByJourneyId(String journeyId) {
		if (journeyId == null || journeyId.isBlank()) {
			return List.of();
		}
		// The store is keyed by flight key, so a journey lookup scans every bucket. Acceptable for
		// the in-memory profile; the JPA adapter uses an index on journey_id.
		return insightsByFlightKey.values().stream()
				.flatMap(List::stream)
				.filter(insight -> journeyId.equals(insight.journeyId()))
				.sorted(Comparator.comparing(JourneyInsight::detectedAt))
				.toList();
	}

	@Override
	public long countByFlightKeyAndType(String flightKey, com.journey.airlinejourney.domain.insight.JourneyInsightType type) {
		if (flightKey == null || flightKey.isBlank() || type == null) {
			return 0;
		}
		return insightsByFlightKey.getOrDefault(flightKey, List.of()).stream()
				.filter(insight -> insight.type() == type)
				.map(JourneyInsight::journeyId)
				.distinct()
				.count();
	}
}
