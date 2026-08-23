package com.journey.airlinejourney.infrastructure.api.overview;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.journey.airlinejourney.application.OverviewQueryService;
import com.journey.airlinejourney.application.OverviewSummary;
import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsight;
import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsightType;
import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventType;
import com.journey.airlinejourney.domain.journeyevent.PaymentFailed;

class OverviewControllerTest {

	private OverviewQueryService queryService;
	private OverviewController controller;

	@BeforeEach
	void setUp() {
		queryService = mock(OverviewQueryService.class);
		controller = new OverviewController(queryService);
	}

	@Test
	void shouldMapApplicationSummaryToResponse() {
		FlightRetailInsight insight = new FlightRetailInsight(
				"insight-1",
				"TK1987::2026-09-01",
				"TK1987",
				"IST",
				"JFK",
				LocalDate.parse("2026-09-01"),
				FlightRetailInsightType.HIGH_PAYMENT_FRICTION_ON_FLIGHT,
				5,
				Instant.parse("2026-08-22T12:30:00Z"),
				"Explanation"
		);
		JourneyEvent event = new PaymentFailed("journey-001", "passenger-001", "CARD_DECLINED",
				Instant.parse("2026-08-22T12:29:00Z"));

		OverviewSummary summary = new OverviewSummary(120, 14, 6, 3, List.of(insight), List.of(event));
		when(queryService.getOverview()).thenReturn(summary);

		ResponseEntity<OverviewResponse> responseEntity = controller.getOverview();

		assertEquals(HttpStatus.OK, responseEntity.getStatusCode());
		OverviewResponse response = responseEntity.getBody();

		OverviewMetricsResponse metrics = response.metrics();
		assertEquals(120, metrics.activeJourneys());
		assertEquals(14, metrics.paymentFriction());
		assertEquals(6, metrics.checkoutAbandonments());
		assertEquals(3, metrics.flightsAtRisk());

		assertEquals(1, response.recentFlightRisks().size());
		RecentFlightRiskResponse risk = response.recentFlightRisks().get(0);
		assertEquals("TK1987::2026-09-01", risk.flightKey());
		assertEquals(FlightRetailInsightType.HIGH_PAYMENT_FRICTION_ON_FLIGHT, risk.type());
		assertEquals(5, risk.affectedJourneyCount());
		assertEquals(Instant.parse("2026-08-22T12:30:00Z"), risk.detectedAt());

		assertEquals(1, response.recentJourneyActivity().size());
		RecentJourneyActivityResponse activity = response.recentJourneyActivity().get(0);
		assertEquals("journey-001", activity.journeyId());
		assertEquals("passenger-001", activity.passengerId());
		assertEquals(JourneyEventType.PAYMENT_FAILED, activity.eventType());
		assertEquals(Instant.parse("2026-08-22T12:29:00Z"), activity.occurredAt());
	}
}
