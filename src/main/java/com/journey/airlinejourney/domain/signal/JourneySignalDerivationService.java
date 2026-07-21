package com.journey.airlinejourney.domain.signal;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import com.journey.airlinejourney.domain.journey.Journey;
import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventType;
import com.journey.airlinejourney.domain.journeystate.BasketStatus;
import com.journey.airlinejourney.domain.journeystate.PaymentStatus;

public class JourneySignalDerivationService {

	private static final double DETERMINISTIC_CONFIDENCE = 1.0;
	private static final double SEQUENCE_CONFIDENCE = 0.8;

	public List<JourneySignal> derive(Journey journey, JourneyEvent latestEvent) {
		return derive(journey, latestEvent, List.of(latestEvent));
	}

	public List<JourneySignal> derive(Journey journey, JourneyEvent latestEvent,
			List<JourneyEvent> recentEvents) {
		if (journey == null) {
			throw new IllegalArgumentException("journey cannot be null");
		}
		if (latestEvent == null) {
			throw new IllegalArgumentException("latestEvent cannot be null");
		}
		if (recentEvents == null) {
			throw new IllegalArgumentException("recentEvents cannot be null");
		}

		return Stream.of(
						derivePaymentFrictionSignal(journey, latestEvent),
						deriveBasketAbandonmentSignal(journey, latestEvent),
						derivePaymentRelatedAbandonmentSignal(journey, latestEvent),
						derivePriceSensitivityIncreasedSignal(journey, latestEvent, recentEvents)
				)
				.flatMap(Optional::stream)
				.toList();
	}

	private Optional<JourneySignal> derivePaymentFrictionSignal(Journey journey, JourneyEvent latestEvent) {
		if (latestEvent.getType() != JourneyEventType.PAYMENT_FAILED) {
			return Optional.empty();
		}
		return Optional.of(signal(journey, latestEvent, JourneySignalType.PAYMENT_FRICTION_DETECTED,
				"Payment failed during checkout"));
	}

	private Optional<JourneySignal> deriveBasketAbandonmentSignal(Journey journey, JourneyEvent latestEvent) {
		if (latestEvent.getType() != JourneyEventType.CHECKOUT_ABANDONED) {
			return Optional.empty();
		}
		if (journey.getBasketStatus() != BasketStatus.ABANDONED) {
			return Optional.empty();
		}
		return Optional.of(signal(journey, latestEvent, JourneySignalType.BASKET_ABANDONMENT_DETECTED,
				"Passenger abandoned checkout after basket activity"));
	}

	private Optional<JourneySignal> derivePaymentRelatedAbandonmentSignal(Journey journey,
			JourneyEvent latestEvent) {
		if (latestEvent.getType() != JourneyEventType.CHECKOUT_ABANDONED) {
			return Optional.empty();
		}
		if (journey.getPaymentStatus() != PaymentStatus.FAILED) {
			return Optional.empty();
		}
		return Optional.of(signal(journey, latestEvent, JourneySignalType.PAYMENT_RELATED_ABANDONMENT_DETECTED,
				"Passenger abandoned checkout after payment failure"));
	}

	private Optional<JourneySignal> derivePriceSensitivityIncreasedSignal(Journey journey,
			JourneyEvent latestEvent, List<JourneyEvent> recentEvents) {
		if (latestEvent.getType() != JourneyEventType.CHECKOUT_ABANDONED) {
			return Optional.empty();
		}
		if (!containsProductRemovedFromBasket(recentEvents)) {
			return Optional.empty();
		}
		return Optional.of(signal(journey, latestEvent, JourneySignalType.PRICE_SENSITIVITY_INCREASED,
				"Passenger removed a product from basket before abandoning checkout", SEQUENCE_CONFIDENCE));
	}

	private boolean containsProductRemovedFromBasket(List<JourneyEvent> recentEvents) {
		return recentEvents.stream()
				.anyMatch(event -> event.getType() == JourneyEventType.PRODUCT_REMOVED_FROM_BASKET);
	}

	private JourneySignal signal(Journey journey, JourneyEvent latestEvent, JourneySignalType signalType,
			String reason) {
		return signal(journey, latestEvent, signalType, reason, DETERMINISTIC_CONFIDENCE);
	}

	private JourneySignal signal(Journey journey, JourneyEvent latestEvent, JourneySignalType signalType,
			String reason, double confidence) {
		return new JourneySignal(UUID.randomUUID().toString(), journey.getPassengerId(), journey.getJourneyId(),
				signalType, latestEvent.getType(), detectedAt(latestEvent), confidence, reason);
	}

	private Instant detectedAt(JourneyEvent latestEvent) {
		return latestEvent.getOccurredAt();
	}
}
