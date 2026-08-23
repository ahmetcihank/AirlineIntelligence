package com.journey.airlinejourney.infrastructure.persistence.jpa;

import java.util.List;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface FlightRetailInsightJpaRepository extends JpaRepository<FlightRetailInsightEntity, String> {

	List<FlightRetailInsightEntity> findByFlightKey(String flightKey);

	@Query("select count(distinct e.flightKey) from FlightRetailInsightEntity e")
	long countDistinctFlightKeys();

	List<FlightRetailInsightEntity> findByOrderByDetectedAtDescInsightIdDesc(Limit limit);
}
