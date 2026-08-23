package com.journey.airlinejourney.infrastructure.persistence;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import com.journey.airlinejourney.domain.journey.Journey;
import com.journey.airlinejourney.domain.journey.JourneyRepository;

public class InMemoryJourneyRepository implements JourneyRepository {

	private final Map<String, Journey> journeysById = new ConcurrentHashMap<>();

	@Override
	public Optional<Journey> findByJourneyId(String journeyId) {
		return Optional.ofNullable(journeysById.get(journeyId));
	}

	@Override
	public Journey save(Journey journey) {
		journeysById.put(journey.getJourneyId(), journey);
		return journey;
	}

	@Override
	public long count() {
		return journeysById.size();
	}
}
