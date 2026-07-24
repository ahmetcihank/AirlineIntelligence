package com.journey.airlinejourney.infrastructure.persistence.jpa;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface FlightRetailInsightJpaRepository extends JpaRepository<FlightRetailInsightEntity, String> {

	List<FlightRetailInsightEntity> findByFlightKey(String flightKey);
}
