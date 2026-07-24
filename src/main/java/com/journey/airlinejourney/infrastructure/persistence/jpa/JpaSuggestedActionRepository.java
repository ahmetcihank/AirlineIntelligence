package com.journey.airlinejourney.infrastructure.persistence.jpa;

import java.util.List;

import com.journey.airlinejourney.domain.action.SuggestedAction;
import com.journey.airlinejourney.domain.action.SuggestedActionRepository;

public class JpaSuggestedActionRepository implements SuggestedActionRepository {

	private final SuggestedActionJpaRepository jpaRepository;

	public JpaSuggestedActionRepository(SuggestedActionJpaRepository jpaRepository) {
		this.jpaRepository = jpaRepository;
	}

	@Override
	public SuggestedAction save(SuggestedAction action) {
		if (action == null) {
			throw new IllegalArgumentException("action cannot be null");
		}
		jpaRepository.save(toEntity(action));
		return action;
	}

	@Override
	public List<SuggestedAction> findByPassengerIdAndJourneyId(String passengerId, String journeyId) {
		if (passengerId == null || passengerId.isBlank()) {
			throw new IllegalArgumentException("passengerId cannot be null or blank");
		}
		if (journeyId == null || journeyId.isBlank()) {
			throw new IllegalArgumentException("journeyId cannot be null or blank");
		}
		return jpaRepository.findByPassengerIdAndJourneyIdOrderBySuggestedAtAsc(passengerId, journeyId).stream()
				.map(this::toDomain).toList();
	}

	private SuggestedActionEntity toEntity(SuggestedAction action) {
		return new SuggestedActionEntity(action.actionId(), action.passengerId(), action.journeyId(),
				action.actionType(), action.sourceInsightId(), action.suggestedAt(), action.reason());
	}

	private SuggestedAction toDomain(SuggestedActionEntity entity) {
		return new SuggestedAction(entity.getActionId(), entity.getPassengerId(), entity.getJourneyId(),
				entity.getActionType(), entity.getSourceInsightId(), entity.getSuggestedAt(), entity.getReason());
	}
}
