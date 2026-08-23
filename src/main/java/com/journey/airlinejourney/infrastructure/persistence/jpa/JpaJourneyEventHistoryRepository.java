package com.journey.airlinejourney.infrastructure.persistence.jpa;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventHistoryRepository;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventType;

import org.springframework.data.domain.Limit;

/**
 * PostgreSQL-backed {@link JourneyEventHistoryRepository}. The full event is stored as a JSONB
 * payload and rehydrated into its concrete subtype on read. Recent events are ordered by
 * {@code occurredAt} with the {@code seq} identity column as a tie-breaker for equal instants.
 */
public class JpaJourneyEventHistoryRepository implements JourneyEventHistoryRepository {

	private final JourneyEventJpaRepository jpaRepository;
	private final JourneyEventJsonMapper jsonMapper;

	public JpaJourneyEventHistoryRepository(JourneyEventJpaRepository jpaRepository,
			JourneyEventJsonMapper jsonMapper) {
		this.jpaRepository = jpaRepository;
		this.jsonMapper = jsonMapper;
	}

	@Override
	public JourneyEvent append(JourneyEvent event) {
		validateEvent(event);
		jpaRepository.save(new JourneyEventEntity(event.getEventId(), event.getEventVersion(), event.getType(),
				event.getJourneyId(), event.getPassengerId(), event.getOccurredAt(), jsonMapper.toJson(event)));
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

		List<JourneyEventEntity> mostRecentFirst = jpaRepository
				.findByPassengerIdAndJourneyIdOrderByOccurredAtDescSeqDesc(passengerId, journeyId, Limit.of(limit));

		List<JourneyEvent> ascending = new ArrayList<>(mostRecentFirst.size());
		for (JourneyEventEntity entity : mostRecentFirst) {
			ascending.add(jsonMapper.fromJson(entity.getEventType(), entity.getPayload()));
		}
		Collections.reverse(ascending);
		return List.copyOf(ascending);
	}

	@Override
	public long countByEventType(JourneyEventType eventType) {
		if (eventType == null) {
			return 0;
		}
		return jpaRepository.countByEventType(eventType);
	}

	@Override
	public List<JourneyEvent> findRecent(int limit) {
		if (limit <= 0) {
			return List.of();
		}

		List<JourneyEventEntity> mostRecentFirst = jpaRepository
				.findByOrderByOccurredAtDescSeqDesc(Limit.of(limit));

		List<JourneyEvent> events = new ArrayList<>(mostRecentFirst.size());
		for (JourneyEventEntity entity : mostRecentFirst) {
			events.add(jsonMapper.fromJson(entity.getEventType(), entity.getPayload()));
		}
		return List.copyOf(events);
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
