package com.journey.airlinejourney.domain.insight;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.journey.airlinejourney.domain.journey.JourneyStage;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventType;
import com.journey.airlinejourney.domain.journeystate.BasketStatus;
import com.journey.airlinejourney.domain.journeystate.BookingStatus;
import com.journey.airlinejourney.domain.journeystate.PassengerJourneyState;
import com.journey.airlinejourney.domain.journeystate.PaymentStatus;
import com.journey.airlinejourney.domain.signal.JourneySignal;
import com.journey.airlinejourney.domain.signal.JourneySignalType;

class JourneyInsightDerivationServiceTest {

	private JourneyInsightDerivationService derivationService;

	@BeforeEach
	void setUp() {
		derivationService = new JourneyInsightDerivationService();
	}

	@Test
	void paymentFrictionDetectedSignalCreatesPaymentFrictionInsight() {
		JourneySignal signal = signal("sig_001", JourneySignalType.PAYMENT_FRICTION_DETECTED);

		List<JourneyInsight> insights = derivationService.derive(state(), List.of(signal), List.of());

		assertEquals(1, insights.size());
		JourneyInsight insight = insights.getFirst();
		assertEquals("P1", insight.passengerId());
		assertEquals("J1", insight.journeyId());
		assertEquals(JourneyInsightType.PAYMENT_FRICTION, insight.type());
		assertEquals(BusinessImpactType.CONVERSION_RISK, insight.businessImpact());
		assertEquals(InsightSeverity.HIGH, insight.severity());
		assertEquals("sig_001", insight.sourceSignalId());
		assertEquals(signal.detectedAt(), insight.detectedAt());
		assertEquals("Passenger reached payment but failed before booking creation. This journey is at risk of abandonment.",
				insight.explanation());
	}

	@Test
	void noMatchingSignalReturnsEmptyInsights() {
		JourneySignal signal = signal("sig_002", JourneySignalType.BASKET_ABANDONMENT_DETECTED);

		List<JourneyInsight> insights = derivationService.derive(state(), List.of(signal), List.of());

		assertTrue(insights.isEmpty());
	}

	private PassengerJourneyState state() {
		return new PassengerJourneyState("P1", "J1", JourneyStage.PAYMENT_ISSUE, BasketStatus.EMPTY,
				PaymentStatus.FAILED, BookingStatus.NOT_BOOKED, JourneyEventType.PAYMENT_FAILED,
				Instant.parse("2026-07-08T10:00:00Z"), Instant.parse("2026-07-08T10:00:00Z"));
	}

	private JourneySignal signal(String signalId, JourneySignalType signalType) {
		return new JourneySignal(signalId, "P1", "J1", signalType, JourneyEventType.PAYMENT_FAILED,
				Instant.parse("2026-07-08T10:00:00Z"), 1.0, "Signal reason");
	}
}
