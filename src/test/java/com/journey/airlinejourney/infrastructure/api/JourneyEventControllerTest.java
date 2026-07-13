package com.journey.airlinejourney.infrastructure.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.journey.airlinejourney.domain.action.SuggestedAction;
import com.journey.airlinejourney.domain.action.SuggestedActionType;
import com.journey.airlinejourney.domain.insight.BusinessImpactType;
import com.journey.airlinejourney.domain.insight.InsightSeverity;
import com.journey.airlinejourney.domain.insight.JourneyInsight;
import com.journey.airlinejourney.domain.insight.JourneyInsightType;
import com.journey.airlinejourney.domain.journey.JourneyStage;
import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;
import com.journey.airlinejourney.application.JourneyEventProcessingResult;
import com.journey.airlinejourney.application.JourneyEventProcessingService;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventType;
import com.journey.airlinejourney.domain.journeystate.BasketStatus;
import com.journey.airlinejourney.domain.journeystate.BookingStatus;
import com.journey.airlinejourney.domain.journeystate.PassengerJourneyState;
import com.journey.airlinejourney.domain.journeystate.PaymentStatus;
import com.journey.airlinejourney.domain.signal.JourneySignal;
import com.journey.airlinejourney.domain.signal.JourneySignalType;

class JourneyEventControllerTest {

	private JourneyEventProcessingService processingService;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		processingService = mock(JourneyEventProcessingService.class);
		mockMvc = MockMvcBuilders.standaloneSetup(new JourneyEventController(processingService))
				.setControllerAdvice(new JourneyEventApiExceptionHandler())
				.build();
	}

	@Test
	void postJourneyEventsWithValidEventReturnsProcessed() throws Exception {
		when(processingService.process(any(JourneyEvent.class))).thenReturn(processedResult());

		mockMvc.perform(post("/journey-events")
						.contentType(MediaType.APPLICATION_JSON)
						.content(validPaymentFailedRequest("evt-1001")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("PROCESSED"))
				.andExpect(jsonPath("$.state.passengerId").value("pax-123"))
				.andExpect(jsonPath("$.state.journeyId").value("journey-456"))
				.andExpect(jsonPath("$.state.journeyStage").value("PAYMENT_ISSUE"))
				.andExpect(jsonPath("$.state.lastEventType").value("PAYMENT_FAILED"))
				.andExpect(jsonPath("$.signals[0].type").value("PAYMENT_FRICTION_DETECTED"))
				.andExpect(jsonPath("$.insights[0].type").value("PAYMENT_FRICTION"))
				.andExpect(jsonPath("$.insights[0].businessImpact").value("CONVERSION_RISK"))
				.andExpect(jsonPath("$.insights[0].severity").value("HIGH"))
				.andExpect(jsonPath("$.suggestedActions[0].type").value("SUGGEST_ALTERNATIVE_PAYMENT_METHOD"));

		verify(processingService).process(any(JourneyEvent.class));
	}

	@Test
	void postJourneyEventsWithDuplicateEventReturnsSkippedDuplicate() throws Exception {
		when(processingService.process(any(JourneyEvent.class))).thenReturn(
				JourneyEventProcessingResult.skippedDuplicate(null));

		mockMvc.perform(post("/journey-events")
						.contentType(MediaType.APPLICATION_JSON)
						.content(validPaymentFailedRequest("evt-duplicate")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("SKIPPED_DUPLICATE"))
				.andExpect(jsonPath("$.state").doesNotExist())
				.andExpect(jsonPath("$.signals").isEmpty())
				.andExpect(jsonPath("$.insights").isEmpty())
				.andExpect(jsonPath("$.suggestedActions").isEmpty());
	}

	@Test
	void postJourneyEventsWithMissingEventIdReturnsBadRequest() throws Exception {
		mockMvc.perform(post("/journey-events")
						.contentType(MediaType.APPLICATION_JSON)
						.content(validPaymentFailedRequest(null)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value("FAILED_VALIDATION"));

		verifyNoInteractions(processingService);
	}

	private JourneyEventProcessingResult processedResult() {
		PassengerJourneyState state = new PassengerJourneyState("pax-123", "journey-456",
				JourneyStage.PAYMENT_ISSUE, BasketStatus.EMPTY, PaymentStatus.FAILED, BookingStatus.NOT_BOOKED,
				JourneyEventType.PAYMENT_FAILED, Instant.parse("2026-07-07T10:15:30Z"),
				Instant.parse("2026-07-07T10:15:30Z"));
		JourneySignal signal = new JourneySignal("sig-1", "pax-123", "journey-456",
				JourneySignalType.PAYMENT_FRICTION_DETECTED, JourneyEventType.PAYMENT_FAILED,
				Instant.parse("2026-07-07T10:15:30Z"), 1.0, "Payment failed during checkout");
		JourneyInsight insight = new JourneyInsight("ins-1", "pax-123", "journey-456",
				JourneyInsightType.PAYMENT_FRICTION, BusinessImpactType.CONVERSION_RISK, InsightSeverity.HIGH,
				"sig-1", Instant.parse("2026-07-07T10:15:30Z"),
				"Passenger reached payment but failed before booking creation. This journey is at risk of abandonment.");
		SuggestedAction action = new SuggestedAction("act-1", "pax-123", "journey-456",
				SuggestedActionType.SUGGEST_ALTERNATIVE_PAYMENT_METHOD, "ins-1",
				Instant.parse("2026-07-07T10:15:31Z"),
				"Payment friction insight indicates checkout conversion risk.");
		return JourneyEventProcessingResult.processed(state, List.of(signal), List.of(insight), List.of(action));
	}

	private String validPaymentFailedRequest(String eventId) {
		String eventIdValue = eventId == null ? "null" : "\"" + eventId + "\"";
		return """
				{
				  "eventId": %s,
				  "passengerId": "pax-123",
				  "journeyId": "journey-456",
				  "eventType": "PAYMENT_FAILED",
				  "occurredAt": "2026-07-07T10:15:30Z",
				  "metadata": {
				    "paymentMethod": "CARD",
				    "amount": "129.99",
				    "currency": "EUR"
				  }
				}
				""".formatted(eventIdValue);
	}
}
