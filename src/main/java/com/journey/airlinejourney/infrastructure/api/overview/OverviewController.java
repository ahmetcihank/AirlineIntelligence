package com.journey.airlinejourney.infrastructure.api.overview;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.journey.airlinejourney.application.OverviewQueryService;
import com.journey.airlinejourney.application.OverviewSummary;

@RestController
@RequestMapping("/overview")
public class OverviewController {

	private final OverviewQueryService queryService;

	public OverviewController(OverviewQueryService queryService) {
		this.queryService = queryService;
	}

	@GetMapping
	public ResponseEntity<OverviewResponse> getOverview() {
		// DTO mapping occurs in the delivery tier
		OverviewSummary summary = queryService.getOverview();
		return ResponseEntity.ok(OverviewResponse.from(summary));
	}
}
