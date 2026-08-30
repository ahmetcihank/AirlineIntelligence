package com.journey.airlinejourney.infrastructure.persistence;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import com.journey.airlinejourney.domain.journey.Journey;
import com.journey.airlinejourney.domain.journey.JourneyRepository;

public class InMemoryJourneyRepository implements JourneyRepository {

	private static final Comparator<Journey> MOST_RECENTLY_UPDATED_FIRST =
			Comparator.comparing(Journey::getUpdatedAt).reversed()
					.thenComparing(Journey::getJourneyId);

	private final Map<String, Journey> journeysById = new ConcurrentHashMap<>();

	@Override
	public Optional<Journey> findByJourneyId(String journeyId) {
		return Optional.ofNullable(journeysById.get(journeyId));
	}

	@Override
	public List<Journey> findAllOrderedByUpdatedAtDesc() {
		return journeysById.values().stream()
				.sorted(MOST_RECENTLY_UPDATED_FIRST)
				.toList();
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
