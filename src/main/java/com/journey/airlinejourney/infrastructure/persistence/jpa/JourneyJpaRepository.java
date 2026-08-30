package com.journey.airlinejourney.infrastructure.persistence.jpa;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface JourneyJpaRepository extends JpaRepository<JourneyEntity, String> {

	List<JourneyEntity> findByOrderByUpdatedAtDescJourneyIdAsc();
}
