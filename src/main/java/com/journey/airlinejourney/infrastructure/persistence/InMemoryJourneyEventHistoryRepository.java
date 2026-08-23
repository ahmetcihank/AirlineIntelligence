package com.journey.airlinejourney.infrastructure.persistence;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventHistoryRepository;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventType;

public class InMemoryJourneyEventHistoryRepository implements JourneyEventHistoryRepository {

	private final List<JourneyEvent> events = new CopyOnWriteArrayList<>();

	@Override
	public JourneyEvent append(JourneyEvent event) {
		validateEvent(event);
		events.add(event);
		return event;
	}

	@Override
	public List<JourneyEvent> findRecentByJourney(String passengerId, String journeyId, int limit) {
		if (limit <= 0) {
			return List.of();
		}
		if (passengerId == null || passengerId.isBlank()) {
			throw new IllegalArgumentException("passengerId cannot be null or blank");
		}
		if (journeyId == null || journeyId.isBlank()) {
			throw new IllegalArgumentException("journeyId cannot be null or blank");
		}

		List<JourneyEvent> matchingEvents = events.stream()
				.filter(event -> passengerId.equals(event.getPassengerId()))
				.filter(event -> journeyId.equals(event.getJourneyId()))
				.sorted(Comparator.comparing(JourneyEvent::getOccurredAt))
				.toList();

		int fromIndex = Math.max(0, matchingEvents.size() - limit);
		return List.copyOf(new ArrayList<>(matchingEvents.subList(fromIndex, matchingEvents.size())));
	}

	@Override
	public long countByEventType(JourneyEventType eventType) {
		if (eventType == null) {
			return 0;
		}
		return events.stream()
				.filter(event -> eventType == event.getType())
				.count();
	}

	@Override
	public List<JourneyEvent> findRecent(int limit) {
		if (limit <= 0) {
			return List.of();
		}
		return events.stream()
				.sorted(Comparator.comparing(JourneyEvent::getOccurredAt).reversed())
				.limit(limit)
				.toList();
	}

	private void validateEvent(JourneyEvent event) {
		if (event == null) {
			throw new IllegalArgumentException("event cannot be null");
		}
		if (event.getEventId() == null || event.getEventId().isBlank()) {
			throw new IllegalArgumentException("eventId cannot be null or blank");
		}
		if (event.getEventVersion() < 1) {
			throw new IllegalArgumentException("eventVersion must be at least 1");
		}
		if (event.getPassengerId() == null || event.getPassengerId().isBlank()) {
			throw new IllegalArgumentException("passengerId cannot be null or blank");
		}
		if (event.getJourneyId() == null || event.getJourneyId().isBlank()) {
			throw new IllegalArgumentException("journeyId cannot be null or blank");
		}
		if (event.getType() == null) {
			throw new IllegalArgumentException("event type cannot be null");
		}
		if (event.getOccurredAt() == null) {
			throw new IllegalArgumentException("occurredAt cannot be null");
		}
	}
}
