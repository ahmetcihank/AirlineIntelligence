package com.journey.airlinejourney.domain.journeyevent;

import java.util.List;

public interface JourneyEventHistoryRepository {

	JourneyEvent append(JourneyEvent event);

	List<JourneyEvent> findRecentByJourney(String passengerId, String journeyId, int limit);

	long countByEventType(JourneyEventType eventType);

	List<JourneyEvent> findRecent(int limit);
}
