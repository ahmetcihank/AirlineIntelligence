package com.journey.airlinejourney.infrastructure.persistence.jpa;

import java.util.List;

import com.journey.airlinejourney.domain.insight.JourneyInsight;
import com.journey.airlinejourney.domain.insight.JourneyInsightRepository;
import com.journey.airlinejourney.domain.insight.JourneyInsightType;

/**
 * PostgreSQL-backed {@link JourneyInsightRepository}. Preserves the in-memory contract: insights
 * without a flight key are not persisted (the store is keyed by flight key), and
 * {@code countByFlightKeyAndType} counts distinct journeys.
 */
public class JpaJourneyInsightRepository implements JourneyInsightRepository {

	private final JourneyInsightJpaRepository jpaRepository;

	public JpaJourneyInsightRepository(JourneyInsightJpaRepository jpaRepository) {
		this.jpaRepository = jpaRepository;
	}

	@Override
	public void save(JourneyInsight insight) {
		if (insight == null) {
			throw new IllegalArgumentException("insight cannot be null");
		}
		if (insight.flightKey() == null || insight.flightKey().isBlank()) {
			return;
		}
		jpaRepository.save(toEntity(insight));
	}

	@Override
	public List<JourneyInsight> findByFlightKey(String flightKey) {
		if (flightKey == null || flightKey.isBlank()) {
			return List.of();
		}
		return jpaRepository.findByFlightKey(flightKey).stream().map(this::toDomain).toList();
	}

	@Override
	public List<JourneyInsight> findByJourneyId(String journeyId) {
		if (journeyId == null || journeyId.isBlank()) {
			return List.of();
		}
		return jpaRepository.findByJourneyIdOrderByDetectedAtAsc(journeyId).stream().map(this::toDomain).toList();
	}

	@Override
	public long countByFlightKeyAndType(String flightKey, JourneyInsightType type) {
		if (flightKey == null || flightKey.isBlank() || type == null) {
			return 0;
		}
		return jpaRepository.countDistinctJourneysByFlightKeyAndType(flightKey, type);
	}

	private JourneyInsightEntity toEntity(JourneyInsight insight) {
		return new JourneyInsightEntity(insight.insightId(), insight.passengerId(), insight.journeyId(),
				insight.type(), insight.businessImpact(), insight.severity(), insight.sourceSignalId(),
				insight.detectedAt(), insight.explanation(), insight.flightKey(), insight.flightNumber(),
				insight.origin(), insight.destination(), insight.departureDate());
	}

	private JourneyInsight toDomain(JourneyInsightEntity entity) {
		return new JourneyInsight(entity.getInsightId(), entity.getPassengerId(), entity.getJourneyId(),
				entity.getType(), entity.getBusinessImpact(), entity.getSeverity(), entity.getSourceSignalId(),
				entity.getDetectedAt(), entity.getExplanation(), entity.getFlightKey(), entity.getFlightNumber(),
				entity.getOrigin(), entity.getDestination(), entity.getDepartureDate());
	}
}
