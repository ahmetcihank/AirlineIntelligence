package com.journey.airlinejourney.application;

import com.journey.airlinejourney.domain.journey.Journey;

public class PassengerJourneyStateProjectionService {

	private final PassengerJourneyStateRepository stateRepository;

	public PassengerJourneyStateProjectionService(PassengerJourneyStateRepository stateRepository) {
		this.stateRepository = stateRepository;
	}

	public PassengerJourneyState projectFrom(Journey journey) {
		if (journey == null) {
			throw new IllegalArgumentException("journey cannot be null");
		}

		PassengerJourneyState state = PassengerJourneyState.fromJourney(journey);
		return stateRepository.save(state);
	}
}
