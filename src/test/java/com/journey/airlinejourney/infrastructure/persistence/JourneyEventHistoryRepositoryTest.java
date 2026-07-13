package com.journey.airlinejourney.infrastructure.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.journey.airlinejourney.domain.journeyevent.CheckoutAbandoned;
import com.journey.airlinejourney.domain.journeyevent.FlightSearched;
import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;
import com.journey.airlinejourney.domain.journeyevent.PaymentFailed;

class JourneyEventHistoryRepositoryTest {

	private InMemoryJourneyEventHistoryRepository repository;

	@BeforeEach
	void setUp() {
		repository = new InMemoryJourneyEventHistoryRepository();
	}

	@Test
	void shouldAppendJourneyEventToHistory() {
		JourneyEvent event = flightSearched("P1", "J1", "2026-07-05T10:00:00Z");

		JourneyEvent appendedEvent = repository.append(event);
		List<JourneyEvent> events = repository.findRecentByJourney("P1", "J1", 10);

		assertSame(event, appendedEvent);
		assertEquals(List.of(event), events);
	}

	@Test
	void shouldReturnRecentEventsForSamePassengerAndJourney() {
		JourneyEvent firstEvent = flightSearched("P1", "J1", "2026-07-05T10:00:00Z");
		JourneyEvent secondEvent = paymentFailed("P1", "J1", "2026-07-05T10:05:00Z");
		repository.append(firstEvent);
		repository.append(secondEvent);

		List<JourneyEvent> events = repository.findRecentByJourney("P1", "J1", 10);

		assertEquals(List.of(firstEvent, secondEvent), events);
	}

	@Test
	void shouldNotReturnEventsFromDifferentPassenger() {
		JourneyEvent targetPassengerEvent = flightSearched("P1", "J1", "2026-07-05T10:00:00Z");
		repository.append(targetPassengerEvent);
		repository.append(flightSearched("P2", "J1", "2026-07-05T10:01:00Z"));

		List<JourneyEvent> events = repository.findRecentByJourney("P1", "J1", 10);

		assertEquals(List.of(targetPassengerEvent), events);
	}

	@Test
	void shouldNotReturnEventsFromDifferentJourney() {
		JourneyEvent targetJourneyEvent = flightSearched("P1", "J1", "2026-07-05T10:00:00Z");
		repository.append(targetJourneyEvent);
		repository.append(flightSearched("P1", "J2", "2026-07-05T10:01:00Z"));

		List<JourneyEvent> events = repository.findRecentByJourney("P1", "J1", 10);

		assertEquals(List.of(targetJourneyEvent), events);
	}

	@Test
	void shouldReturnEventsOrderedByOccurredAt() {
		JourneyEvent laterEvent = paymentFailed("P1", "J1", "2026-07-05T10:10:00Z");
		JourneyEvent earlierEvent = flightSearched("P1", "J1", "2026-07-05T10:00:00Z");
		JourneyEvent middleEvent = checkoutAbandoned("P1", "J1", "2026-07-05T10:05:00Z");
		repository.append(laterEvent);
		repository.append(earlierEvent);
		repository.append(middleEvent);

		List<JourneyEvent> events = repository.findRecentByJourney("P1", "J1", 10);

		assertEquals(List.of(earlierEvent, middleEvent, laterEvent), events);
	}

	@Test
	void shouldRespectRecentEventsLimit() {
		JourneyEvent firstEvent = flightSearched("P1", "J1", "2026-07-05T10:00:00Z");
		JourneyEvent secondEvent = paymentFailed("P1", "J1", "2026-07-05T10:05:00Z");
		JourneyEvent thirdEvent = checkoutAbandoned("P1", "J1", "2026-07-05T10:10:00Z");
		repository.append(firstEvent);
		repository.append(secondEvent);
		repository.append(thirdEvent);

		List<JourneyEvent> events = repository.findRecentByJourney("P1", "J1", 2);

		assertEquals(List.of(secondEvent, thirdEvent), events);
	}

	@Test
	void shouldReturnEmptyHistoryWhenLimitIsZero() {
		repository.append(flightSearched("P1", "J1", "2026-07-05T10:00:00Z"));

		List<JourneyEvent> events = repository.findRecentByJourney("P1", "J1", 0);

		assertTrue(events.isEmpty());
	}

	private JourneyEvent flightSearched(String passengerId, String journeyId, String occurredAt) {
		return new FlightSearched(journeyId, passengerId, "IST", "LHR", LocalDate.parse("2026-08-01"),
				Instant.parse(occurredAt));
	}

	private JourneyEvent paymentFailed(String passengerId, String journeyId, String occurredAt) {
		return new PaymentFailed(journeyId, passengerId, "CARD_DECLINED", Instant.parse(occurredAt));
	}

	private JourneyEvent checkoutAbandoned(String passengerId, String journeyId, String occurredAt) {
		return new CheckoutAbandoned(journeyId, passengerId, "Passenger left checkout", Instant.parse(occurredAt));
	}
}
