package com.journey.airlinejourney.domain.signal;

import java.util.List;

public interface JourneySignalRepository {

	JourneySignal save(JourneySignal signal);

	List<JourneySignal> findByJourneyId(String journeyId);

	long countBySignalType(JourneySignalType signalType);
}
