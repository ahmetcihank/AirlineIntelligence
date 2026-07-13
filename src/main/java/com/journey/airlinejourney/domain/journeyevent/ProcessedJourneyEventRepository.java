package com.journey.airlinejourney.domain.journeyevent;

public interface ProcessedJourneyEventRepository {

	boolean existsByEventId(String eventId);

	void markProcessed(String eventId);
}
