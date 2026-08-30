package com.journey.airlinejourney.infrastructure.persistence.jpa;

import java.util.List;

import com.journey.airlinejourney.domain.insight.JourneyInsightType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface JourneyInsightJpaRepository extends JpaRepository<JourneyInsightEntity, String> {

	List<JourneyInsightEntity> findByFlightKey(String flightKey);

	List<JourneyInsightEntity> findByJourneyIdOrderByDetectedAtAsc(String journeyId);

	@Query("select count(distinct e.journeyId) from JourneyInsightEntity e "
			+ "where e.flightKey = :flightKey and e.type = :type")
	long countDistinctJourneysByFlightKeyAndType(@Param("flightKey") String flightKey,
			@Param("type") JourneyInsightType type);
}
