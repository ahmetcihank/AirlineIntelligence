package com.journey.airlinejourney.infrastructure.persistence.jpa;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SuggestedActionJpaRepository extends JpaRepository<SuggestedActionEntity, String> {

	List<SuggestedActionEntity> findByPassengerIdAndJourneyIdOrderBySuggestedAtAsc(String passengerId, String journeyId);
}
