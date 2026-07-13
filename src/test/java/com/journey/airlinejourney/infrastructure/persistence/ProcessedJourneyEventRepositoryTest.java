package com.journey.airlinejourney.infrastructure.persistence;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ProcessedJourneyEventRepositoryTest {

	private InMemoryProcessedJourneyEventRepository repository;

	@BeforeEach
	void setUp() {
		repository = new InMemoryProcessedJourneyEventRepository();
	}

	@Test
	void shouldReturnFalseWhenEventIdWasNotProcessedBefore() {
		assertFalse(repository.existsByEventId("evt_001"));
	}

	@Test
	void shouldReturnTrueWhenEventIdWasProcessedBefore() {
		repository.markProcessed("evt_001");

		assertTrue(repository.existsByEventId("evt_001"));
	}

	@Test
	void shouldRejectBlankEventId() {
		assertThrows(IllegalArgumentException.class, () -> repository.existsByEventId(" "));
		assertThrows(IllegalArgumentException.class, () -> repository.markProcessed(" "));
	}
}
