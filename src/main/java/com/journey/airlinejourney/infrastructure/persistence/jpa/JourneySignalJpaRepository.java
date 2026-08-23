package com.journey.airlinejourney.infrastructure.persistence.jpa;

import java.util.List;

import com.journey.airlinejourney.domain.signal.JourneySignalType;

import org.springframework.data.jpa.repository.JpaRepository;

public interface JourneySignalJpaRepository extends JpaRepository<JourneySignalEntity, String> {

	List<JourneySignalEntity> findByJourneyId(String journeyId);

	long countBySignalType(JourneySignalType signalType);
}
