package com.journey.airlinejourney.infrastructure.persistence.jpa;

import java.util.List;

import com.journey.airlinejourney.domain.signal.JourneySignal;
import com.journey.airlinejourney.domain.signal.JourneySignalRepository;
import com.journey.airlinejourney.domain.signal.JourneySignalType;

public class JpaJourneySignalRepository implements JourneySignalRepository {

	private final JourneySignalJpaRepository jpaRepository;

	public JpaJourneySignalRepository(JourneySignalJpaRepository jpaRepository) {
		this.jpaRepository = jpaRepository;
	}

	@Override
	public JourneySignal save(JourneySignal signal) {
		if (signal == null) {
			throw new IllegalArgumentException("signal cannot be null");
		}
		jpaRepository.save(toEntity(signal));
		return signal;
	}

	@Override
	public List<JourneySignal> findByJourneyId(String journeyId) {
		return jpaRepository.findByJourneyId(journeyId).stream().map(this::toDomain).toList();
	}

	@Override
	public long countBySignalType(JourneySignalType signalType) {
		if (signalType == null) {
			return 0;
		}
		return jpaRepository.countBySignalType(signalType);
	}

	private JourneySignalEntity toEntity(JourneySignal signal) {
		return new JourneySignalEntity(signal.signalId(), signal.passengerId(), signal.journeyId(),
				signal.signalType(), signal.sourceEventType(), signal.detectedAt(), signal.confidence(),
				signal.reason());
	}

	private JourneySignal toDomain(JourneySignalEntity entity) {
		return new JourneySignal(entity.getSignalId(), entity.getPassengerId(), entity.getJourneyId(),
				entity.getSignalType(), entity.getSourceEventType(), entity.getDetectedAt(), entity.getConfidence(),
				entity.getReason());
	}
}
