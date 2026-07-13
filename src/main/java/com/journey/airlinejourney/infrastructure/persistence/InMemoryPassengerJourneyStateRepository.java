package com.journey.airlinejourney.infrastructure.persistence;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import com.journey.airlinejourney.domain.journeystate.PassengerJourneyState;
import com.journey.airlinejourney.domain.journeystate.PassengerJourneyStateRepository;

public class InMemoryPassengerJourneyStateRepository implements PassengerJourneyStateRepository {

	private final Map<String, PassengerJourneyState> statesByJourneyId = new ConcurrentHashMap<>();

	@Override
	public Optional<PassengerJourneyState> findByJourneyId(String journeyId) {
		return Optional.ofNullable(statesByJourneyId.get(journeyId));
	}

	@Override
	public PassengerJourneyState findOrCreate(String passengerId, String journeyId) {
		return statesByJourneyId.computeIfAbsent(journeyId,
				key -> PassengerJourneyState.initial(passengerId, journeyId, Instant.now()));
	}

	@Override
	public PassengerJourneyState save(PassengerJourneyState state) {
		statesByJourneyId.put(state.getJourneyId(), state);
		return state;
	}
}
