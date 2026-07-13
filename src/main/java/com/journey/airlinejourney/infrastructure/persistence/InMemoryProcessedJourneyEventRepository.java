package com.journey.airlinejourney.infrastructure.persistence;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.journey.airlinejourney.domain.journeyevent.ProcessedJourneyEventRepository;

public class InMemoryProcessedJourneyEventRepository implements ProcessedJourneyEventRepository {

	private final Set<String> processedEventIds = ConcurrentHashMap.newKeySet();

	@Override
	public boolean existsByEventId(String eventId) {
		validateEventId(eventId);
		return processedEventIds.contains(eventId);
	}

	@Override
	public void markProcessed(String eventId) {
		validateEventId(eventId);
		processedEventIds.add(eventId);
	}

	private void validateEventId(String eventId) {
		if (eventId == null || eventId.isBlank()) {
			throw new IllegalArgumentException("eventId cannot be null or blank");
		}
	}
}
