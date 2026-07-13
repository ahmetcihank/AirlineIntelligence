package com.journey.airlinejourney.domain.flightinsight;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.journey.airlinejourney.domain.insight.BusinessImpactType;
import com.journey.airlinejourney.domain.insight.InsightSeverity;
import com.journey.airlinejourney.domain.insight.JourneyInsight;
import com.journey.airlinejourney.domain.insight.JourneyInsightType;
import com.journey.airlinejourney.domain.journey.JourneyStage;
import com.journey.airlinejourney.domain.journeyevent.FlightContext;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventType;
import com.journey.airlinejourney.domain.journeystate.BasketStatus;
import com.journey.airlinejourney.domain.journeystate.BookingStatus;
import com.journey.airlinejourney.domain.journeystate.PassengerJourneyState;
import com.journey.airlinejourney.domain.journeystate.PaymentStatus;

class FlightRetailInsightAggregationServiceTest {

	private FlightRetailInsightAggregationService aggregationService;

	@BeforeEach
	void setUp() {
		aggregationService = new FlightRetailInsightAggregationService();
	}

	@Test
	void paymentFrictionInsightsBelowThresholdProduceNoFlightRetailInsight() {
		List<JourneyInsight> insights = List.of(
				paymentFrictionInsight("journey-001", flightContext()),
				paymentFrictionInsight("journey-002", flightContext()));

		List<FlightRetailInsight> flightInsights = aggregationService.aggregate(stateWithFlight(), insights);

		assertTrue(flightInsights.isEmpty());
	}

	@Test
	void paymentFrictionInsightsAtThresholdProduceHighPaymentFrictionOnFlight() {
		List<JourneyInsight> insights = List.of(
				paymentFrictionInsight("journey-001", flightContext()),
				paymentFrictionInsight("journey-002", flightContext()),
				paymentFrictionInsight("journey-003", flightContext()));

		List<FlightRetailInsight> flightInsights = aggregationService.aggregate(stateWithFlight(), insights);

		assertEquals(1, flightInsights.size());
		FlightRetailInsight insight = flightInsights.getFirst();
		assertEquals(FlightRetailInsightType.HIGH_PAYMENT_FRICTION_ON_FLIGHT, insight.getType());
		assertEquals("EZY1234::2026-08-01", insight.getFlightKey());
		assertEquals("EZY1234", insight.getFlightNumber());
		assertEquals("LGW", insight.getOrigin());
		assertEquals("AMS", insight.getDestination());
		assertEquals(LocalDate.parse("2026-08-01"), insight.getDepartureDate());
		assertEquals(FlightRetailImpactType.CONVERSION_RISK, insight.getImpact());
		assertEquals(FlightRetailInsightSeverity.HIGH, insight.getSeverity());
		assertEquals(3, insight.getAffectedJourneyCount());
	}

	@Test
	void insightsFromDifferentFlightsAreNotCountedTogether() {
		List<JourneyInsight> insights = List.of(
				paymentFrictionInsight("journey-001", flightContext()),
				paymentFrictionInsight("journey-002", flightContext()),
				paymentFrictionInsight("journey-003",
						new FlightContext("EZY9999", "LGW", "AMS", LocalDate.parse("2026-08-01"))));

		List<FlightRetailInsight> flightInsights = aggregationService.aggregate(stateWithFlight(), insights);

		assertTrue(flightInsights.isEmpty());
	}

	@Test
	void missingFlightContextSkipsAggregation() {
		PassengerJourneyState state = new PassengerJourneyState("pax-001", "journey-001",
				JourneyStage.PAYMENT_ISSUE, BasketStatus.EMPTY, PaymentStatus.FAILED,
				BookingStatus.NOT_BOOKED, JourneyEventType.PAYMENT_FAILED,
				Instant.parse("2026-07-05T10:00:00Z"), Instant.parse("2026-07-05T10:00:00Z"));

		List<FlightRetailInsight> flightInsights = aggregationService.aggregate(state,
				List.of(paymentFrictionInsight("journey-001", flightContext())));

		assertTrue(flightInsights.isEmpty());
	}

	private PassengerJourneyState stateWithFlight() {
		return new PassengerJourneyState("pax-003", "journey-003", JourneyStage.PAYMENT_ISSUE,
				BasketStatus.EMPTY, PaymentStatus.FAILED, BookingStatus.NOT_BOOKED,
				JourneyEventType.PAYMENT_FAILED, Instant.parse("2026-07-05T10:02:00Z"),
				Instant.parse("2026-07-05T10:02:00Z"), flightContext(), null, null);
	}

	private JourneyInsight paymentFrictionInsight(String journeyId, FlightContext flightContext) {
		return new JourneyInsight("insight-" + journeyId, "pax-" + journeyId, journeyId,
				JourneyInsightType.PAYMENT_FRICTION, BusinessImpactType.CONVERSION_RISK, InsightSeverity.HIGH,
				"signal-" + journeyId, Instant.parse("2026-07-05T10:00:00Z"), "Payment friction",
				flightContext.flightKey(), flightContext.flightNumber(), flightContext.origin(),
				flightContext.destination(), flightContext.departureDate());
	}

	private FlightContext flightContext() {
		return new FlightContext("EZY1234", "LGW", "AMS", LocalDate.parse("2026-08-01"));
	}
}
