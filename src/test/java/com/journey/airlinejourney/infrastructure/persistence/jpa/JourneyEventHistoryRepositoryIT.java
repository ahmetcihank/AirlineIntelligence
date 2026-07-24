package com.journey.airlinejourney.infrastructure.persistence.jpa;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;

import com.journey.airlinejourney.domain.journeyevent.CheckoutAbandoned;
import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventHistoryRepository;
import com.journey.airlinejourney.domain.journeyevent.PaymentFailed;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class JourneyEventHistoryRepositoryIT extends AbstractPostgresIntegrationTest {

	@Autowired
	private JourneyEventHistoryRepository repository;

	private PaymentFailed paymentFailed(String journeyId, String passengerId, String eventId, Instant occurredAt) {
		return new PaymentFailed(journeyId, passengerId, "CARD_DECLINED", occurredAt, eventId, 1);
	}

	@Test
	void appendsAndReturnsRecentEventsInAscendingOrder() {
		String journeyId = "J-EH-order";
		repository.append(paymentFailed(journeyId, "P1", "e1", Instant.parse("2026-07-20T10:00:00Z")));
		repository.append(paymentFailed(journeyId, "P1", "e2", Instant.parse("2026-07-20T10:01:00Z")));
		repository.append(paymentFailed(journeyId, "P1", "e3", Instant.parse("2026-07-20T10:02:00Z")));

		List<JourneyEvent> recent = repository.findRecentByJourney("P1", journeyId, 2);

		assertEquals(List.of("e2", "e3"), recent.stream().map(JourneyEvent::getEventId).toList());
	}

	@Test
	void breaksOccurredAtTiesByInsertionOrder() {
		String journeyId = "J-EH-ties";
		Instant sameInstant = Instant.parse("2026-07-20T11:00:00Z");
		repository.append(paymentFailed(journeyId, "P1", "first", sameInstant));
		repository.append(paymentFailed(journeyId, "P1", "second", sameInstant));

		List<JourneyEvent> recent = repository.findRecentByJourney("P1", journeyId, 10);

		assertEquals(List.of("first", "second"), recent.stream().map(JourneyEvent::getEventId).toList());
	}

	@Test
	void rehydratesEventsIntoTheirConcreteSubtype() {
		String journeyId = "J-EH-type";
		repository.append(paymentFailed(journeyId, "P1", "pf", Instant.parse("2026-07-20T12:00:00Z")));
		repository.append(new CheckoutAbandoned(journeyId, "P1", "TIMEOUT",
				Instant.parse("2026-07-20T12:01:00Z"), "ca", 1));

		List<JourneyEvent> recent = repository.findRecentByJourney("P1", journeyId, 10);

		assertInstanceOf(PaymentFailed.class, recent.get(0));
		assertInstanceOf(CheckoutAbandoned.class, recent.get(1));
	}

	@Test
	void isolatesEventsByPassengerAndJourney() {
		repository.append(paymentFailed("J-EH-iso", "P1", "mine", Instant.parse("2026-07-20T13:00:00Z")));
		repository.append(paymentFailed("J-EH-iso", "P2", "other", Instant.parse("2026-07-20T13:01:00Z")));

		List<JourneyEvent> recent = repository.findRecentByJourney("P1", "J-EH-iso", 10);

		assertEquals(List.of("mine"), recent.stream().map(JourneyEvent::getEventId).toList());
	}

	@Test
	void returnsEmptyForNonPositiveLimit() {
		assertTrue(repository.findRecentByJourney("P1", "J-EH-order", 0).isEmpty());
	}
}
