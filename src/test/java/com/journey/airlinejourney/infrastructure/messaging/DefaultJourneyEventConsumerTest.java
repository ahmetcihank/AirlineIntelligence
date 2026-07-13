package com.journey.airlinejourney.infrastructure.messaging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentCaptor.forClass;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.journey.airlinejourney.domain.journey.JourneyStage;
import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;
import com.journey.airlinejourney.application.JourneyEventProcessingResult;
import com.journey.airlinejourney.application.JourneyEventProcessingService;
import com.journey.airlinejourney.application.JourneyEventProcessingStatus;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventType;
import com.journey.airlinejourney.domain.journeystate.BasketStatus;
import com.journey.airlinejourney.domain.journeystate.BookingStatus;
import com.journey.airlinejourney.domain.journeystate.PassengerJourneyState;
import com.journey.airlinejourney.domain.journeystate.PaymentStatus;

class DefaultJourneyEventConsumerTest {

	private JourneyEventProcessingService processingService;
	private DefaultJourneyEventConsumer consumer;

	@BeforeEach
	void setUp() {
		processingService = mock(JourneyEventProcessingService.class);
		consumer = new DefaultJourneyEventConsumer(processingService);
	}

	@Test
	void consumeValidMessageDelegatesToJourneyEventProcessingService() {
		JourneyEventProcessingResult expectedResult = processedResult();
		when(processingService.process(any(JourneyEvent.class))).thenReturn(expectedResult);

		consumer.consume(validMessage("evt-1001"));

		verify(processingService).process(any(JourneyEvent.class));
	}

	@Test
	void consumeReturnsJourneyEventProcessingResultFromProcessingService() {
		JourneyEventProcessingResult expectedResult = processedResult();
		when(processingService.process(any(JourneyEvent.class))).thenReturn(expectedResult);

		JourneyEventProcessingResult result = consumer.consume(validMessage("evt-1001"));

		assertSame(expectedResult, result);
	}

	@Test
	void consumerConvertsJourneyEventMessageToJourneyEvent() {
		when(processingService.process(any(JourneyEvent.class))).thenReturn(processedResult());
		ArgumentCaptor<JourneyEvent> eventCaptor = forClass(JourneyEvent.class);

		consumer.consume(validMessage("evt-1001"));

		verify(processingService).process(eventCaptor.capture());
		JourneyEvent event = eventCaptor.getValue();
		assertEquals("evt-1001", event.getEventId());
		assertEquals(1, event.getEventVersion());
		assertEquals("pax-123", event.getPassengerId());
		assertEquals("journey-456", event.getJourneyId());
		assertEquals(JourneyEventType.PAYMENT_FAILED, event.getType());
		assertEquals(Instant.parse("2026-07-07T10:15:30Z"), event.getOccurredAt());
	}

	@Test
	void consumerDoesNotHandleDuplicateLogicItself() {
		JourneyEventProcessingResult duplicateResult = JourneyEventProcessingResult.skippedDuplicate(null);
		when(processingService.process(any(JourneyEvent.class))).thenReturn(duplicateResult);

		JourneyEventProcessingResult result = consumer.consume(validMessage("evt-duplicate"));

		assertSame(duplicateResult, result);
		assertEquals(JourneyEventProcessingStatus.SKIPPED_DUPLICATE, result.status());
		verify(processingService).process(any(JourneyEvent.class));
	}

	private JourneyEventMessage validMessage(String eventId) {
		return new JourneyEventMessage(eventId, "pax-123", "journey-456", "PAYMENT_FAILED",
				Instant.parse("2026-07-07T10:15:30Z"), Map.of("failureReason", "CARD_DECLINED"));
	}

	private JourneyEventProcessingResult processedResult() {
		PassengerJourneyState state = new PassengerJourneyState("pax-123", "journey-456",
				JourneyStage.PAYMENT_ISSUE, BasketStatus.EMPTY, PaymentStatus.FAILED, BookingStatus.NOT_BOOKED,
				JourneyEventType.PAYMENT_FAILED, Instant.parse("2026-07-07T10:15:30Z"),
				Instant.parse("2026-07-07T10:15:30Z"));
		return JourneyEventProcessingResult.processed(state, List.of(), List.of(), List.of());
	}
}
