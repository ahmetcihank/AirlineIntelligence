package com.journey.airlinejourney.domain.signal;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventType;
import com.journey.airlinejourney.domain.journeystate.BasketStatus;
import com.journey.airlinejourney.domain.journeystate.PassengerJourneyState;
import com.journey.airlinejourney.domain.journeystate.PaymentStatus;

public class JourneySignalDerivationService {

	private static final double DETERMINISTIC_CONFIDENCE = 1.0;
	private static final double SEQUENCE_CONFIDENCE = 0.8;

	private final JourneySignalRepository signalRepository;

	public JourneySignalDerivationService(JourneySignalRepository signalRepository) {
		this.signalRepository = signalRepository;
	}

	public List<JourneySignal> derive(PassengerJourneyState state, JourneyEvent latestEvent) {
		return derive(state, latestEvent, List.of(latestEvent));
	}

	public List<JourneySignal> derive(PassengerJourneyState state, JourneyEvent latestEvent,
			List<JourneyEvent> recentEvents) {
		if (state == null) {
			throw new IllegalArgumentException("state cannot be null");
		}
		if (latestEvent == null) {
			throw new IllegalArgumentException("latestEvent cannot be null");
		}
		if (recentEvents == null) {
			throw new IllegalArgumentException("recentEvents cannot be null");
		}

		return Stream.of(
						derivePaymentFrictionSignal(state, latestEvent),
						deriveBasketAbandonmentSignal(state, latestEvent),
						derivePaymentRelatedAbandonmentSignal(state, latestEvent),
						derivePriceSensitivityIncreasedSignal(state, latestEvent, recentEvents)
				)
				.flatMap(Optional::stream)
				.map(signalRepository::save)
				.toList();
	}

	private Optional<JourneySignal> derivePaymentFrictionSignal(PassengerJourneyState state,
			JourneyEvent latestEvent) {
		if (latestEvent.getType() != JourneyEventType.PAYMENT_FAILED) {
			return Optional.empty();
		}
		return Optional.of(signal(state, latestEvent, JourneySignalType.PAYMENT_FRICTION_DETECTED,
				"Payment failed during checkout"));
	}

	private Optional<JourneySignal> deriveBasketAbandonmentSignal(PassengerJourneyState state,
			JourneyEvent latestEvent) {
		if (latestEvent.getType() != JourneyEventType.CHECKOUT_ABANDONED) {
			return Optional.empty();
		}
		if (state.getBasketStatus() != BasketStatus.ABANDONED) {
			return Optional.empty();
		}
		return Optional.of(signal(state, latestEvent, JourneySignalType.BASKET_ABANDONMENT_DETECTED,
				"Passenger abandoned checkout after basket activity"));
	}

	private Optional<JourneySignal> derivePaymentRelatedAbandonmentSignal(PassengerJourneyState state,
			JourneyEvent latestEvent) {
		if (latestEvent.getType() != JourneyEventType.CHECKOUT_ABANDONED) {
			return Optional.empty();
		}
		if (state.getPaymentStatus() != PaymentStatus.FAILED) {
			return Optional.empty();
		}
		return Optional.of(signal(state, latestEvent, JourneySignalType.PAYMENT_RELATED_ABANDONMENT_DETECTED,
				"Passenger abandoned checkout after payment failure"));
	}

	private Optional<JourneySignal> derivePriceSensitivityIncreasedSignal(PassengerJourneyState state,
			JourneyEvent latestEvent, List<JourneyEvent> recentEvents) {
		if (latestEvent.getType() != JourneyEventType.CHECKOUT_ABANDONED) {
			return Optional.empty();
		}
		if (!containsProductRemovedFromBasket(recentEvents)) {
			return Optional.empty();
		}
		return Optional.of(signal(state, latestEvent, JourneySignalType.PRICE_SENSITIVITY_INCREASED,
				"Passenger removed a product from basket before abandoning checkout", SEQUENCE_CONFIDENCE));
	}

	private boolean containsProductRemovedFromBasket(List<JourneyEvent> recentEvents) {
		return recentEvents.stream()
				.anyMatch(event -> event.getType() == JourneyEventType.PRODUCT_REMOVED_FROM_BASKET);
	}

	private JourneySignal signal(PassengerJourneyState state, JourneyEvent latestEvent, JourneySignalType signalType,
			String reason) {
		return signal(state, latestEvent, signalType, reason, DETERMINISTIC_CONFIDENCE);
	}

	private JourneySignal signal(PassengerJourneyState state, JourneyEvent latestEvent, JourneySignalType signalType,
			String reason, double confidence) {
		return new JourneySignal(UUID.randomUUID().toString(), state.getPassengerId(), state.getJourneyId(),
				signalType, latestEvent.getType(), detectedAt(latestEvent), confidence, reason);
	}

	private Instant detectedAt(JourneyEvent latestEvent) {
		return latestEvent.getOccurredAt();
	}
}
