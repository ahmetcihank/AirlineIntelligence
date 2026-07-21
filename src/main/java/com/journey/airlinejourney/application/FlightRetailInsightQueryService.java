package com.journey.airlinejourney.application;

import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Service;

import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsight;
import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsightRepository;

@Service
public class FlightRetailInsightQueryService {

	private final FlightRetailInsightRepository repository;

	public FlightRetailInsightQueryService(FlightRetailInsightRepository repository) {
		this.repository = repository;
	}

	public List<FlightRetailInsight> findByFlightKey(String flightKey) {
		String normalizedFlightKey = normalizeFlightKey(flightKey);

		List<FlightRetailInsight> insights = repository.findByFlightKey(normalizedFlightKey);

		return insights.stream()
				.sorted(Comparator.comparing(FlightRetailInsight::getDetectedAt).reversed())
				.toList();
	}

	private String normalizeFlightKey(String flightKey) {
		if (flightKey == null || flightKey.isBlank()) {
			throw new IllegalArgumentException("flightKey must not be blank");
		}
		return flightKey.trim();
	}
}
