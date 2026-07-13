package com.journey.airlinejourney.infrastructure.api;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;
import com.journey.airlinejourney.application.JourneyEventProcessingResult;
import com.journey.airlinejourney.application.JourneyEventProcessingService;

@RestController
@RequestMapping("/journey-events")
public class JourneyEventController {

	private final JourneyEventProcessingService processingService;

	public JourneyEventController(JourneyEventProcessingService processingService) {
		this.processingService = processingService;
	}

	@PostMapping
	public JourneyEventProcessingResponse receive(@RequestBody JourneyEventRequest request) {
		JourneyEvent event = request.toDomain();
		JourneyEventProcessingResult result = processingService.process(event);
		return JourneyEventProcessingResponse.from(result);
	}
}
