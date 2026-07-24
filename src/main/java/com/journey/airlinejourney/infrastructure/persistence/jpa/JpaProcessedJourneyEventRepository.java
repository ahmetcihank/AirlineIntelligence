package com.journey.airlinejourney.infrastructure.persistence.jpa;

import java.time.Clock;
import java.time.Instant;

import com.journey.airlinejourney.domain.journeyevent.ProcessedJourneyEventRepository;

/**
 * PostgreSQL-backed {@link ProcessedJourneyEventRepository}. The {@code event_id} primary key is the
 * idempotency guard that survives restarts; participating in the caller's transaction means a rolled
 * back {@code process(...)} also rolls back the processed mark.
 */
public class JpaProcessedJourneyEventRepository implements ProcessedJourneyEventRepository {

	private final ProcessedJourneyEventJpaRepository jpaRepository;
	private final Clock clock;

	public JpaProcessedJourneyEventRepository(ProcessedJourneyEventJpaRepository jpaRepository, Clock clock) {
		this.jpaRepository = jpaRepository;
		this.clock = clock;
	}

	@Override
	public boolean existsByEventId(String eventId) {
		validateEventId(eventId);
		return jpaRepository.existsById(eventId);
	}

	@Override
	public void markProcessed(String eventId) {
		validateEventId(eventId);
		jpaRepository.save(new ProcessedJourneyEventEntity(eventId, Instant.now(clock)));
	}

	private void validateEventId(String eventId) {
		if (eventId == null || eventId.isBlank()) {
			throw new IllegalArgumentException("eventId cannot be null or blank");
		}
	}
}
