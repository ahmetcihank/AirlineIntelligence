package com.journey.airlinejourney.domain.signal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.journey.airlinejourney.domain.journey.Journey;
import com.journey.airlinejourney.domain.journeyevent.CheckoutAbandoned;
import com.journey.airlinejourney.domain.journeyevent.FlightSearched;
import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventType;
import com.journey.airlinejourney.domain.journeyevent.PaymentFailed;
import com.journey.airlinejourney.domain.journeyevent.ProductRemovedFromBasket;
import com.journey.airlinejourney.domain.journeystate.PassengerJourneyState;
import com.journey.airlinejourney.infrastructure.persistence.InMemoryJourneySignalRepository;

class JourneySignalDerivationServiceTest {

	private InMemoryJourneySignalRepository signalRepository;
	private JourneySignalDerivationService derivationService;

	@BeforeEach
	void setUp() {
		signalRepository = new InMemoryJourneySignalRepository();
		derivationService = new JourneySignalDerivationService(signalRepository);
	}

	@Test
	void shouldDerivePaymentFrictionSignalWhenPaymentFails() {
		PaymentFailed event = new PaymentFailed("J1", "P1", "CARD_DECLINED",
				Instant.parse("2026-07-05T10:00:00Z"));
		PassengerJourneyState state = projectState(event);

		List<JourneySignal> signals = derivationService.derive(state, event);

		assertEquals(1, signals.size());
		assertSignal(signals.getFirst(), JourneySignalType.PAYMENT_FRICTION_DETECTED, "P1", "J1",
				JourneyEventType.PAYMENT_FAILED, "Payment failed during checkout");
		assertEquals(signals, signalRepository.findByJourneyId("J1"));
	}

	@Test
	void shouldDeriveBasketAbandonmentSignalWhenCheckoutIsAbandoned() {
		CheckoutAbandoned event = new CheckoutAbandoned("J1", "P1", "Passenger left checkout",
				Instant.parse("2026-07-05T10:05:00Z"));
		PassengerJourneyState state = projectState(event);

		List<JourneySignal> signals = derivationService.derive(state, event);

		assertEquals(1, signals.size());
		assertSignal(signals.getFirst(), JourneySignalType.BASKET_ABANDONMENT_DETECTED, "P1", "J1",
				JourneyEventType.CHECKOUT_ABANDONED, "Passenger abandoned checkout after basket activity");
	}

	@Test
	void shouldDerivePaymentRelatedAbandonmentWhenCheckoutIsAbandonedAfterPaymentFailure() {
		Journey journey = Journey.createPending("J1", "P1", Instant.parse("2026-07-05T09:00:00Z"));
		PaymentFailed paymentFailed = new PaymentFailed("J1", "P1", "CARD_DECLINED",
				Instant.parse("2026-07-05T10:00:00Z"));
		journey.apply(paymentFailed);
		CheckoutAbandoned checkoutAbandoned = new CheckoutAbandoned("J1", "P1", "Passenger left checkout",
				Instant.parse("2026-07-05T10:05:00Z"));
		journey.apply(checkoutAbandoned);
		PassengerJourneyState state = PassengerJourneyState.fromJourney(journey);

		List<JourneySignal> signals = derivationService.derive(state, checkoutAbandoned);

		assertEquals(2, signals.size());
		assertTrue(signals.stream().anyMatch(signal ->
				matches(signal, JourneySignalType.BASKET_ABANDONMENT_DETECTED,
						"Passenger abandoned checkout after basket activity")));
		assertTrue(signals.stream().anyMatch(signal ->
				matches(signal, JourneySignalType.PAYMENT_RELATED_ABANDONMENT_DETECTED,
						"Passenger abandoned checkout after payment failure")));
		signals.forEach(signal -> assertSignalCommonFields(signal, "P1", "J1",
				JourneyEventType.CHECKOUT_ABANDONED));
	}

	@Test
	void shouldDerivePriceSensitivityIncreasedWhenCheckoutAbandonedAfterProductRemovedFromBasket() {
		Journey journey = Journey.createPending("J1", "P1", Instant.parse("2026-07-05T09:00:00Z"));
		ProductRemovedFromBasket productRemoved = new ProductRemovedFromBasket("J1", "P1", null,
				Instant.parse("2026-07-05T10:03:00Z"));
		journey.apply(productRemoved);
		CheckoutAbandoned checkoutAbandoned = new CheckoutAbandoned("J1", "P1", "Passenger left checkout",
				Instant.parse("2026-07-05T10:05:00Z"));
		journey.apply(checkoutAbandoned);
		PassengerJourneyState state = PassengerJourneyState.fromJourney(journey);

		List<JourneySignal> signals = derivationService.derive(state, checkoutAbandoned,
				List.of(productRemoved, checkoutAbandoned));

		assertTrue(signals.stream().anyMatch(signal ->
				matches(signal, JourneySignalType.PRICE_SENSITIVITY_INCREASED,
						"Passenger removed a product from basket before abandoning checkout")));
		JourneySignal signal = findSignal(signals, JourneySignalType.PRICE_SENSITIVITY_INCREASED);
		assertSignalCommonFields(signal, "P1", "J1", JourneyEventType.CHECKOUT_ABANDONED, 0.8);
	}

	@Test
	void shouldNotDerivePriceSensitivityIncreasedWhenOnlyProductRemovedFromBasketHappens() {
		ProductRemovedFromBasket event = new ProductRemovedFromBasket("J1", "P1", null,
				Instant.parse("2026-07-05T10:03:00Z"));
		PassengerJourneyState state = projectState(event);

		List<JourneySignal> signals = derivationService.derive(state, event, List.of(event));

		assertTrue(signals.stream()
				.noneMatch(signal -> signal.signalType() == JourneySignalType.PRICE_SENSITIVITY_INCREASED));
	}

	@Test
	void shouldNotDerivePriceSensitivityIncreasedWhenCheckoutAbandonedWithoutProductRemovedFromBasket() {
		CheckoutAbandoned event = new CheckoutAbandoned("J1", "P1", "Passenger left checkout",
				Instant.parse("2026-07-05T10:05:00Z"));
		PassengerJourneyState state = projectState(event);

		List<JourneySignal> signals = derivationService.derive(state, event, List.of(event));

		assertTrue(signals.stream()
				.noneMatch(signal -> signal.signalType() == JourneySignalType.PRICE_SENSITIVITY_INCREASED));
	}

	@Test
	void shouldNotDeriveSignalForNonSignalEvent() {
		JourneyEvent event = new FlightSearched("J1", "P1", "IST", "LHR",
				null, Instant.parse("2026-07-05T09:00:00Z"));
		PassengerJourneyState state = projectState(event);

		List<JourneySignal> signals = derivationService.derive(state, event);

		assertTrue(signals.isEmpty());
	}

	/**
	 * Helper: creates a Journey, applies the event, and returns the projected state.
	 */
	private PassengerJourneyState projectState(JourneyEvent event) {
		Journey journey = Journey.createPending("J1", "P1", Instant.parse("2026-07-05T08:00:00Z"));
		journey.apply(event);
		return PassengerJourneyState.fromJourney(journey);
	}

	private void assertSignal(JourneySignal signal, JourneySignalType signalType, String passengerId,
			String journeyId, JourneyEventType sourceEventType, String reason) {
		assertSignalCommonFields(signal, passengerId, journeyId, sourceEventType, 1.0);
		assertEquals(signalType, signal.signalType());
		assertEquals(reason, signal.reason());
	}

	private void assertSignalCommonFields(JourneySignal signal, String passengerId, String journeyId,
			JourneyEventType sourceEventType) {
		assertSignalCommonFields(signal, passengerId, journeyId, sourceEventType, 1.0);
	}

	private void assertSignalCommonFields(JourneySignal signal, String passengerId, String journeyId,
			JourneyEventType sourceEventType, double confidence) {
		assertEquals(passengerId, signal.passengerId());
		assertEquals(journeyId, signal.journeyId());
		assertEquals(sourceEventType, signal.sourceEventType());
		assertEquals(confidence, signal.confidence());
	}

	private boolean matches(JourneySignal signal, JourneySignalType signalType, String reason) {
		return signal.signalType() == signalType && signal.reason().equals(reason);
	}

	private JourneySignal findSignal(List<JourneySignal> signals, JourneySignalType signalType) {
		return signals.stream()
				.filter(signal -> signal.signalType() == signalType)
				.findFirst()
				.orElseThrow();
	}
}
