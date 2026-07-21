package com.journey.airlinejourney.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsight;
import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsightType;
import com.journey.airlinejourney.infrastructure.persistence.InMemoryFlightRetailInsightRepository;

class FlightRetailInsightQueryServiceTest {

	private InMemoryFlightRetailInsightRepository repository;
	private FlightRetailInsightQueryService queryService;

	@BeforeEach
	void setUp() {
		repository = new InMemoryFlightRetailInsightRepository();
		queryService = new FlightRetailInsightQueryService(repository);
	}

	@Test
	void shouldReturnExistingFlightInsightsOrderedByDetectedAtDescending() {
		String flightKey = "PC-1234-2026-07-20";

		FlightRetailInsight older = createInsight(flightKey, Instant.parse("2026-07-20T09:00:00Z"));
		FlightRetailInsight newer = createInsight(flightKey, Instant.parse("2026-07-20T11:00:00Z"));
		FlightRetailInsight middle = createInsight(flightKey, Instant.parse("2026-07-20T10:00:00Z"));

		repository.save(older);
		repository.save(newer);
		repository.save(middle);

		List<FlightRetailInsight> results = queryService.findByFlightKey(flightKey);

		assertEquals(3, results.size());
		assertEquals(newer.getInsightId(), results.get(0).getInsightId());
		assertEquals(middle.getInsightId(), results.get(1).getInsightId());
		assertEquals(older.getInsightId(), results.get(2).getInsightId());
	}

	@Test
	void shouldReturnEmptyListWhenNoRecords() {
		List<FlightRetailInsight> results = queryService.findByFlightKey("UNKNOWN-FLIGHT");
		assertTrue(results.isEmpty());
	}

	@Test
	void shouldRejectBlankFlightKey() {
		assertThrows(IllegalArgumentException.class, () -> queryService.findByFlightKey(null));
		assertThrows(IllegalArgumentException.class, () -> queryService.findByFlightKey("   "));
	}

	@Test
	void shouldNormalizeFlightKey() {
		String flightKey = " PC-1234 ";
		repository.save(createInsight("PC-1234", Instant.now()));

		List<FlightRetailInsight> results = queryService.findByFlightKey(flightKey);

		assertEquals(1, results.size());
		assertEquals("PC-1234", results.get(0).getFlightKey());
	}

	private FlightRetailInsight createInsight(String flightKey, Instant detectedAt) {
		return new FlightRetailInsight(
				UUID.randomUUID().toString(),
				flightKey,
				"PC1234",
				"SAW",
				"AYT",
				LocalDate.parse("2026-07-20"),
				FlightRetailInsightType.HIGH_PAYMENT_FRICTION_ON_FLIGHT,
				5,
				detectedAt,
				"Explanation"
		);
	}
}
