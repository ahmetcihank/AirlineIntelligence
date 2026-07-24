package com.journey.airlinejourney.infrastructure.persistence.jpa;

import java.util.List;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JourneyEventJpaRepository extends JpaRepository<JourneyEventEntity, Long> {

	List<JourneyEventEntity> findByPassengerIdAndJourneyIdOrderByOccurredAtDescSeqDesc(
			String passengerId, String journeyId, Limit limit);
}
