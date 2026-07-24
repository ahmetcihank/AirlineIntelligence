package com.journey.airlinejourney.infrastructure.persistence.jpa;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;

import com.journey.airlinejourney.application.JourneyEventProcessingService;
import com.journey.airlinejourney.domain.journey.JourneyRepository;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventHistoryRepository;
import com.journey.airlinejourney.domain.journeyevent.PaymentFailed;
import com.journey.airlinejourney.domain.journeyevent.ProcessedJourneyEventRepository;
import com.journey.airlinejourney.domain.signal.JourneySignalDerivationService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * Verifies that {@code process(...)} runs inside a real database transaction: when a step fails
 * after the journey and event history have been written, the whole unit of work rolls back and
 * nothing is persisted (including the processed-event mark).
 */
class JourneyEventProcessingTransactionIT extends AbstractPostgresIntegrationTest {

	@Autowired
	private JourneyEventProcessingService processingService;
	@Autowired
	private JourneyRepository journeyRepository;
	@Autowired
	private JourneyEventHistoryRepository eventHistoryRepository;
	@Autowired
	private ProcessedJourneyEventRepository processedEventRepository;

	@MockitoBean
	private JourneySignalDerivationService signalDerivationService;

	@Test
	void rollsBackAllWritesWhenProcessingFails() {
		when(signalDerivationService.derive(any(), any(), any()))
				.thenThrow(new RuntimeException("boom during signal derivation"));

		PaymentFailed event = new PaymentFailed("ROLLBACK-J", "ROLLBACK-P", "CARD_DECLINED",
				Instant.parse("2026-07-20T10:00:00Z"), "ROLLBACK-EVT", 1);

		assertThrows(RuntimeException.class, () -> processingService.process(event));

		assertTrue(journeyRepository.findByJourneyId("ROLLBACK-J").isEmpty(), "journey should be rolled back");
		List<?> recent = eventHistoryRepository.findRecentByJourney("ROLLBACK-P", "ROLLBACK-J", 10);
		assertTrue(recent.isEmpty(), "event history should be rolled back");
		assertTrue(!processedEventRepository.existsByEventId("ROLLBACK-EVT"), "event must not be marked processed");
	}
}
