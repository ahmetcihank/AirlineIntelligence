package com.journey.airlinejourney.infrastructure.messaging;

import com.journey.airlinejourney.application.JourneyEventConsumer;
import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;
import com.journey.airlinejourney.application.JourneyEventProcessingResult;
import com.journey.airlinejourney.application.JourneyEventProcessingService;

public class DefaultJourneyEventConsumer implements JourneyEventConsumer {

	private final JourneyEventProcessingService processingService;

	public DefaultJourneyEventConsumer(JourneyEventProcessingService processingService) {
		this.processingService = processingService;
	}

	@Override
	public JourneyEventProcessingResult consume(JourneyEventMessage message) {
		if (message == null) {
			throw new IllegalArgumentException("message cannot be null");
		}

		JourneyEvent event = message.toDomain();
		return processingService.process(event);
	}
}
