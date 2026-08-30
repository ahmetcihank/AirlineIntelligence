package com.journey.airlinejourney.infrastructure.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.journey.airlinejourney.domain.journey.Journey;

class JourneyRepositoryTest {

	private InMemoryJourneyRepository repository;

	@BeforeEach
	void setUp() {
		repository = new InMemoryJourneyRepository();
	}

	@Test
	void shouldReturnJourneysMostRecentlyUpdatedFirst() {
		repository.save(Journey.start("J1", "P1", Instant.parse("2026-08-22T10:00:00Z")));
		repository.save(Journey.start("J2", "P2", Instant.parse("2026-08-22T12:00:00Z")));
		repository.save(Journey.start("J3", "P3", Instant.parse("2026-08-22T11:00:00Z")));

		List<String> journeyIds = repository.findAllOrderedByUpdatedAtDesc().stream()
				.map(Journey::getJourneyId)
				.toList();

		assertEquals(List.of("J2", "J3", "J1"), journeyIds);
	}

	@Test
	void shouldBreakUpdatedAtTiesByJourneyIdAscending() {
		Instant sameInstant = Instant.parse("2026-08-22T10:00:00Z");
		repository.save(Journey.start("J-C", "P3", sameInstant));
		repository.save(Journey.start("J-A", "P1", sameInstant));
		repository.save(Journey.start("J-B", "P2", sameInstant));

		List<String> journeyIds = repository.findAllOrderedByUpdatedAtDesc().stream()
				.map(Journey::getJourneyId)
				.toList();

		assertEquals(List.of("J-A", "J-B", "J-C"), journeyIds);
	}

	@Test
	void shouldReturnEmptyListWhenNoJourneysPersisted() {
		assertTrue(repository.findAllOrderedByUpdatedAtDesc().isEmpty());
	}
}
