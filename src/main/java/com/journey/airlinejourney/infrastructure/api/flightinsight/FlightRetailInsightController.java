package com.journey.airlinejourney.infrastructure.api.flightinsight;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.journey.airlinejourney.application.FlightRetailInsightQueryService;
import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsight;

@RestController
@RequestMapping("/flight-retail-insights")
public class FlightRetailInsightController {

	private final FlightRetailInsightQueryService queryService;

	public FlightRetailInsightController(FlightRetailInsightQueryService queryService) {
		this.queryService = queryService;
	}

	@GetMapping("/{flightKey}")
	public ResponseEntity<FlightRetailInsightResponse> getByFlightKey(@PathVariable String flightKey) {
		// DTO mapping occurs in the delivery tier
		List<FlightRetailInsight> domainInsights = queryService.findByFlightKey(flightKey);
		FlightRetailInsightResponse response = FlightRetailInsightResponse.from(flightKey, domainInsights);
		return ResponseEntity.ok(response);
	}
}
