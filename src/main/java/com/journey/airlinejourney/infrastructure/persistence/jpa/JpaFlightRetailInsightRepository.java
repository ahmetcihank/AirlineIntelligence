package com.journey.airlinejourney.infrastructure.persistence.jpa;

import java.util.List;

import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsight;
import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsightRepository;

/**
 * PostgreSQL-backed {@link FlightRetailInsightRepository}. {@code save} upserts by {@code insightId}
 * (the derivation service produces a deterministic id per flight key + type), so re-deriving an
 * insight replaces the previous row rather than creating a duplicate.
 */
public class JpaFlightRetailInsightRepository implements FlightRetailInsightRepository {

	private final FlightRetailInsightJpaRepository jpaRepository;

	public JpaFlightRetailInsightRepository(FlightRetailInsightJpaRepository jpaRepository) {
		this.jpaRepository = jpaRepository;
	}

	@Override
	public void save(FlightRetailInsight insight) {
		if (insight == null) {
			throw new IllegalArgumentException("insight cannot be null");
		}
		jpaRepository.save(toEntity(insight));
	}

	@Override
	public List<FlightRetailInsight> findByFlightKey(String flightKey) {
		return jpaRepository.findByFlightKey(flightKey).stream().map(this::toDomain).toList();
	}

	private FlightRetailInsightEntity toEntity(FlightRetailInsight insight) {
		return new FlightRetailInsightEntity(insight.getInsightId(), insight.getFlightKey(),
				insight.getFlightNumber(), insight.getOrigin(), insight.getDestination(), insight.getDepartureDate(),
				insight.getType(), insight.getAffectedJourneyCount(), insight.getDetectedAt(),
				insight.getExplanation());
	}

	private FlightRetailInsight toDomain(FlightRetailInsightEntity entity) {
		return new FlightRetailInsight(entity.getInsightId(), entity.getFlightKey(), entity.getFlightNumber(),
				entity.getOrigin(), entity.getDestination(), entity.getDepartureDate(), entity.getType(),
				entity.getAffectedJourneyCount(), entity.getDetectedAt(), entity.getExplanation());
	}
}
