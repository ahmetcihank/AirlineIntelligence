package com.journey.airlinejourney.infrastructure.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.journey.airlinejourney.domain.action.SuggestedAction;
import com.journey.airlinejourney.domain.action.SuggestedActionType;

class SuggestedActionRepositoryTest {

	private InMemorySuggestedActionRepository repository;

	@BeforeEach
	void setUp() {
		repository = new InMemorySuggestedActionRepository();
	}

	@Test
	void shouldReturnSuggestedActionsForSamePassengerAndJourneyOrderedBySuggestedAt() {
		SuggestedAction laterAction = action("A2", "P1", "J1", Instant.parse("2026-07-07T10:05:00Z"));
		SuggestedAction earlierAction = action("A1", "P1", "J1", Instant.parse("2026-07-07T10:00:00Z"));
		repository.save(laterAction);
		repository.save(earlierAction);

		List<SuggestedAction> actions = repository.findByPassengerIdAndJourneyId("P1", "J1");

		assertEquals(List.of(earlierAction, laterAction), actions);
	}

	@Test
	void shouldNotReturnSuggestedActionsFromDifferentPassengerOrJourney() {
		SuggestedAction targetAction = action("A1", "P1", "J1", Instant.parse("2026-07-07T10:00:00Z"));
		repository.save(targetAction);
		repository.save(action("A2", "P2", "J1", Instant.parse("2026-07-07T10:01:00Z")));
		repository.save(action("A3", "P1", "J2", Instant.parse("2026-07-07T10:02:00Z")));

		List<SuggestedAction> actions = repository.findByPassengerIdAndJourneyId("P1", "J1");

		assertEquals(List.of(targetAction), actions);
	}

	private SuggestedAction action(String actionId, String passengerId, String journeyId, Instant suggestedAt) {
		return new SuggestedAction(actionId, passengerId, journeyId,
				SuggestedActionType.SUGGEST_ALTERNATIVE_PAYMENT_METHOD,
				"INS-" + actionId, suggestedAt, "Reason");
	}
}
