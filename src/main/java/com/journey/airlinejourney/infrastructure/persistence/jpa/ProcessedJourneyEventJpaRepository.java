package com.journey.airlinejourney.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ProcessedJourneyEventJpaRepository extends JpaRepository<ProcessedJourneyEventEntity, String> {
}
