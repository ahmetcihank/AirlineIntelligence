package com.journey.airlinejourney.infrastructure.persistence.jpa;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface JourneySignalJpaRepository extends JpaRepository<JourneySignalEntity, String> {

	List<JourneySignalEntity> findByJourneyId(String journeyId);
}
