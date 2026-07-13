package com.journey.airlinejourney.domain.journeystate;

import java.util.Optional;

public interface PassengerJourneyStateRepository {

	Optional<PassengerJourneyState> findByJourneyId(String journeyId);

	PassengerJourneyState findOrCreate(String passengerId, String journeyId);

	PassengerJourneyState save(PassengerJourneyState state);
}
