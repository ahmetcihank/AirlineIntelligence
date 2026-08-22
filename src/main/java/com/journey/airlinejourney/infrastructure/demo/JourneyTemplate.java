package com.journey.airlinejourney.infrastructure.demo;

/**
 * The predefined passenger-journey shapes the demo generator emits. Each template maps to a fixed
 * sequence of {@code JourneyEvent}s built by {@link DemoDataGenerator}. Templates are intentionally
 * a demo/infrastructure concept: they describe raw facts to feed the pipeline, not domain rules.
 */
public enum JourneyTemplate {

	/** FLIGHT_SEARCHED → OFFER_VIEWED → PRODUCT_ADDED_TO_BASKET → BOOKING_CREATED. */
	SUCCESSFUL,

	/** FLIGHT_SEARCHED → OFFER_VIEWED → PRODUCT_ADDED_TO_BASKET → PAYMENT_FAILED × 2 → CHECKOUT_ABANDONED. */
	PAYMENT_FRICTION,

	/** ... → PRODUCT_ADDED_TO_BASKET(BAG) → PRODUCT_REMOVED_FROM_BASKET(BAG) → CHECKOUT_ABANDONED. */
	BAGGAGE_ABANDONMENT,

	/** ... → PRODUCT_ADDED_TO_BASKET(SEAT) → PRODUCT_REMOVED_FROM_BASKET(SEAT) → CHECKOUT_ABANDONED. */
	SEAT_ABANDONMENT
}
