package com.journey.airlinejourney.application;

import com.journey.airlinejourney.infrastructure.messaging.JourneyEventMessage;

public interface JourneyEventConsumer {

	JourneyEventProcessingResult consume(JourneyEventMessage message);
}
