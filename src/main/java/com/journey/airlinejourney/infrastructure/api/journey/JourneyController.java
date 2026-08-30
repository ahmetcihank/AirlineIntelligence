package com.journey.airlinejourney.infrastructure.api.journey;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.journey.airlinejourney.application.JourneyQueryService;
import com.journey.airlinejourney.application.JourneySummary;

@RestController
@RequestMapping("/journeys")
public class JourneyController {

	private final JourneyQueryService queryService;

	public JourneyController(JourneyQueryService queryService) {
		this.queryService = queryService;
	}

	@GetMapping
	public ResponseEntity<List<JourneySummaryResponse>> listJourneys() {
		// DTO mapping occurs in the delivery tier
		List<JourneySummary> summaries = queryService.listJourneys();
		return ResponseEntity.ok(summaries.stream().map(JourneySummaryResponse::from).toList());
	}

	/**
	 * An unknown journey maps to 404 with an empty body. Note that it must not be signalled with
	 * {@code IllegalArgumentException}: the global
	 * {@link com.journey.airlinejourney.infrastructure.api.JourneyEventApiExceptionHandler} maps
	 * that to a 400 validation-failure response.
	 */
	@GetMapping("/{journeyId}")
	public ResponseEntity<JourneyDetailResponse> getJourney(@PathVariable String journeyId) {
		return queryService.findJourneyDetail(journeyId)
				.map(JourneyDetailResponse::from)
				.map(ResponseEntity::ok)
				.orElseGet(() -> ResponseEntity.notFound().build());
	}
}
