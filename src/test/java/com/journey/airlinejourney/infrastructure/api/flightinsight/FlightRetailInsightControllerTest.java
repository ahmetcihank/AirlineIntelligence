package com.journey.airlinejourney.infrastructure.api.flightinsight;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.journey.airlinejourney.application.FlightRetailInsightQueryService;
import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsight;
import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsightType;

class FlightRetailInsightControllerTest {

	private FlightRetailInsightQueryService queryService;
	private FlightRetailInsightController controller;

	@BeforeEach
	void setUp() {
		queryService = mock(FlightRetailInsightQueryService.class);
		controller = new FlightRetailInsightController(queryService);
	}

	@Test
	void shouldReturnExistingInsights() {
		String flightKey = "PC-1234-2026-07-20";

		FlightRetailInsight insight = new FlightRetailInsight(
				"13f074fc-416b-4d95-b861-06a14a28565e",
				flightKey,
				"PC1234",
				"SAW",
				"AYT",
				LocalDate.parse("2026-07-20"),
				FlightRetailInsightType.HIGH_PAYMENT_FRICTION_ON_FLIGHT,
				5,
				Instant.parse("2026-07-20T10:15:30Z"),
				"Explanation text"
		);

		when(queryService.findByFlightKey(flightKey)).thenReturn(List.of(insight));

		ResponseEntity<FlightRetailInsightResponse> responseEntity = controller.getByFlightKey(flightKey);

		assertEquals(HttpStatus.OK, responseEntity.getStatusCode());
		FlightRetailInsightResponse response = responseEntity.getBody();

		assertEquals(flightKey, response.flightKey());
		assertEquals("PC1234", response.flightNumber());
		assertEquals("SAW", response.origin());
		assertEquals("AYT", response.destination());
		assertEquals(LocalDate.parse("2026-07-20"), response.departureDate());
		assertEquals(1, response.insights().size());

		FlightRetailInsightItemResponse item = response.insights().get(0);
		assertEquals("13f074fc-416b-4d95-b861-06a14a28565e", item.insightId());
		assertEquals(FlightRetailInsightType.HIGH_PAYMENT_FRICTION_ON_FLIGHT, item.type());
		assertEquals(5, item.affectedJourneyCount());
		assertEquals("Explanation text", item.explanation());
		assertEquals(Instant.parse("2026-07-20T10:15:30Z"), item.detectedAt());
	}

	@Test
	void shouldReturnEmptyResponseWhenNoInsightsExist() {
		String flightKey = "PC-1234-2026-07-20";

		when(queryService.findByFlightKey(flightKey)).thenReturn(List.of());

		ResponseEntity<FlightRetailInsightResponse> responseEntity = controller.getByFlightKey(flightKey);

		assertEquals(HttpStatus.OK, responseEntity.getStatusCode());
		FlightRetailInsightResponse response = responseEntity.getBody();

		assertEquals(flightKey, response.flightKey());
		assertNull(response.flightNumber());
		assertNull(response.origin());
		assertNull(response.destination());
		assertNull(response.departureDate());
		assertEquals(0, response.insights().size());
	}
}
