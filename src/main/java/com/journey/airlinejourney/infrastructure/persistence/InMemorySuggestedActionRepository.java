package com.journey.airlinejourney.infrastructure.persistence;

import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import com.journey.airlinejourney.domain.action.SuggestedAction;
import com.journey.airlinejourney.domain.action.SuggestedActionRepository;

public class InMemorySuggestedActionRepository implements SuggestedActionRepository {

	private final List<SuggestedAction> actions = new CopyOnWriteArrayList<>();

	@Override
	public SuggestedAction save(SuggestedAction action) {
		if (action == null) {
			throw new IllegalArgumentException("action cannot be null");
		}
		actions.add(action);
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

		return actions.stream()
				.filter(action -> passengerId.equals(action.passengerId()))
				.filter(action -> journeyId.equals(action.journeyId()))
				.sorted(Comparator.comparing(SuggestedAction::suggestedAt))
				.toList();
	}
}
