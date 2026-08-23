package com.journey.airlinejourney.infrastructure.persistence.jpa;

import java.util.List;

import com.journey.airlinejourney.domain.journeyevent.JourneyEventType;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JourneyEventJpaRepository extends JpaRepository<JourneyEventEntity, Long> {

	List<JourneyEventEntity> findByPassengerIdAndJourneyIdOrderByOccurredAtDescSeqDesc(
			String passengerId, String journeyId, Limit limit);

	long countByEventType(JourneyEventType eventType);

	List<JourneyEventEntity> findByOrderByOccurredAtDescSeqDesc(Limit limit);
}
