package com.journey.airlinejourney.infrastructure.persistence;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.journey.airlinejourney.domain.signal.JourneySignal;
import com.journey.airlinejourney.domain.signal.JourneySignalRepository;
import com.journey.airlinejourney.domain.signal.JourneySignalType;

public class InMemoryJourneySignalRepository implements JourneySignalRepository {

	private final Map<String, List<JourneySignal>> signalsByJourneyId = new ConcurrentHashMap<>();

	@Override
	public JourneySignal save(JourneySignal signal) {
		signalsByJourneyId.compute(signal.journeyId(), (journeyId, signals) -> {
			List<JourneySignal> updatedSignals = signals == null ? new ArrayList<>() : new ArrayList<>(signals);
			updatedSignals.add(signal);
			return List.copyOf(updatedSignals);
		});
		return signal;
	}

	@Override
	public List<JourneySignal> findByJourneyId(String journeyId) {
		return signalsByJourneyId.getOrDefault(journeyId, List.of());
	}

	@Override
	public long countBySignalType(JourneySignalType signalType) {
		if (signalType == null) {
			return 0;
		}
		return signalsByJourneyId.values().stream()
				.flatMap(List::stream)
				.filter(signal -> signalType == signal.signalType())
				.count();
	}
}
