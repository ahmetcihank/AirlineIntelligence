package com.journey.ancillary.domain;

import java.time.Instant;
import java.util.Collection;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventType;
import com.journey.airlinejourney.domain.journeyevent.OfferContext;
import com.journey.airlinejourney.domain.journeyevent.ProductContext;
import com.journey.airlinejourney.domain.journeyevent.ProductType;

/**
 * Labels one journey's relationship with each ancillary product.
 *
 * <p>The Java half of a definition that also exists as SQL in {@code journey_product_outcome};
 * {@code JourneyProductOutcomeParityTest} asserts the two agree. The {@code CASE} arms in that
 * view and the branches here are deliberately in the same order — that order <em>is</em> the
 * specification, so changing one without the other silently changes what the product means.
 *
 * <p>Only journeys that booked are classified. A journey that never booked did not skip the bag;
 * it skipped the ticket, which is a different funnel and a different question.
 */
public class JourneyOutcomeClassifier {

	/**
	 * @param events       one journey's events, in any order
	 * @param catalog      which fares already include which products
	 * @param trackingSince when ANCILLARY_OFFER_SHOWN started being produced; bookings before it
	 *                      cannot be called unseen, only unmeasured
	 * @return an outcome for every product type, or an empty map when the journey never booked
	 */
	public Map<ProductType, AncillaryOutcome> classify(Collection<JourneyEvent> events,
			FareFamilyCatalog catalog, Instant trackingSince) {

		if (events == null || events.isEmpty()) {
			return Map.of();
		}

		List<JourneyEvent> ordered = events.stream()
				.sorted(java.util.Comparator.comparing(JourneyEvent::occurredAt))
				.toList();

		Instant bookedAt = bookedAt(ordered);
		if (bookedAt == null) {
			return Map.of();
		}

		String fareFamily = resolveFareFamily(ordered);
		Signals signals = collectSignals(ordered, bookedAt);

		Map<ProductType, AncillaryOutcome> outcomes = new EnumMap<>(ProductType.class);
		for (ProductType productType : ProductType.values()) {
			outcomes.put(productType,
					classifyOne(productType, signals, fareFamily, catalog, bookedAt, trackingSince));
		}
		return outcomes;
	}

	private AncillaryOutcome classifyOne(ProductType productType, Signals signals, String fareFamily,
			FareFamilyCatalog catalog, Instant bookedAt, Instant trackingSince) {

		ProductSignals product = signals.forType(productType);

		// The order below is the definition. Keep it in step with the view's CASE arms.
		if (product.bought()) {
			return AncillaryOutcome.BOUGHT;
		}
		if (fareFamily != null && catalog != null && catalog.includes(fareFamily, productType)) {
			return AncillaryOutcome.INCLUDED_IN_FARE;
		}
		if (product.anyAdd() && product.anyRemove()) {
			return signals.paymentFailedBetween(product.firstAddAt(), product.lastRemoveAt())
					? AncillaryOutcome.REMOVED_AFTER_PAY_FAIL
					: AncillaryOutcome.ADDED_REMOVED;
		}
		if (product.anyShown()) {
			return AncillaryOutcome.SHOWN_NOT_ADDED;
		}
		if (trackingSince != null && bookedAt.isBefore(trackingSince)) {
			return AncillaryOutcome.UNTRACKED;
		}
		return AncillaryOutcome.NOT_SHOWN;
	}

	// --- Signal collection ------------------------------------------------------------------------

	private Instant bookedAt(List<JourneyEvent> ordered) {
		for (JourneyEvent event : ordered) {
			if (event.type() == JourneyEventType.BOOKING_CREATED) {
				return event.occurredAt();
			}
		}
		return null;
	}

	/**
	 * The fare the journey is on, resolved exactly as the Journey aggregate resolves it so that the
	 * in-memory answer matches the {@code journey.fare_family} column the SQL view reads: the
	 * booked fare wins over anything merely browsed, and browsing after booking changes nothing.
	 */
	private String resolveFareFamily(List<JourneyEvent> ordered) {
		String fareFamily = null;
		boolean booked = false;
		for (JourneyEvent event : ordered) {
			if (event.type() == JourneyEventType.OFFER_VIEWED && booked) {
				continue;
			}
			OfferContext offer = event.optionalOfferContext().orElse(null);
			if (offer != null && offer.fareFamily().isPresent()) {
				fareFamily = offer.fareFamily().get();
			}
			if (event.type() == JourneyEventType.BOOKING_CREATED) {
				booked = true;
			}
		}
		return fareFamily;
	}

	private Signals collectSignals(List<JourneyEvent> ordered, Instant bookedAt) {
		Map<ProductType, MutableProductSignals> byType = new EnumMap<>(ProductType.class);
		Map<ProductType, Map<String, Long>> netByProduct = new EnumMap<>(ProductType.class);
		List<Instant> paymentFailures = new java.util.ArrayList<>();

		for (JourneyEvent event : ordered) {
			if (event.type() == JourneyEventType.PAYMENT_FAILED) {
				paymentFailures.add(event.occurredAt());
				continue;
			}
			// Everything after the booking belongs to a different question: post-booking ancillary
			// sales are their own metric, not evidence about this checkout.
			if (event.occurredAt().isAfter(bookedAt)) {
				continue;
			}
			ProductContext product = event.optionalProductContext().orElse(null);
			if (product == null || product.productType() == null) {
				continue;
			}
			ProductType type = product.productType();
			MutableProductSignals signals = byType.computeIfAbsent(type, key -> new MutableProductSignals());

			switch (event.type()) {
				case PRODUCT_ADDED_TO_BASKET -> {
					signals.anyAdd = true;
					signals.firstAddAt = signals.firstAddAt == null ? event.occurredAt() : signals.firstAddAt;
					netByProduct.computeIfAbsent(type, key -> new LinkedHashMap<>())
							.merge(String.valueOf(product.productId()), 1L, Long::sum);
				}
				case PRODUCT_REMOVED_FROM_BASKET -> {
					signals.anyRemove = true;
					signals.lastRemoveAt = event.occurredAt();
					netByProduct.computeIfAbsent(type, key -> new LinkedHashMap<>())
							.merge(String.valueOf(product.productId()), -1L, Long::sum);
				}
				case ANCILLARY_OFFER_SHOWN -> signals.anyShown = true;
				default -> {
					// Other event types carry a product context but say nothing about basket intent.
				}
			}
		}

		// Bought is decided per individual product, not on the type's net total, so that dropping
		// one bag and keeping another still counts as having bought a bag - which is exactly how
		// the bucket's attached_bookings counts it.
		Map<ProductType, Boolean> bought = new EnumMap<>(ProductType.class);
		netByProduct.forEach((type, quantities) ->
				bought.put(type, quantities.values().stream().anyMatch(quantity -> quantity > 0)));

		Map<ProductType, ProductSignals> frozen = new EnumMap<>(ProductType.class);
		for (ProductType type : ProductType.values()) {
			MutableProductSignals signals = byType.getOrDefault(type, new MutableProductSignals());
			frozen.put(type, new ProductSignals(bought.getOrDefault(type, false), signals.anyAdd,
					signals.anyRemove, signals.anyShown, signals.firstAddAt, signals.lastRemoveAt));
		}
		return new Signals(frozen, List.copyOf(paymentFailures));
	}

	// --- Internal value types -----------------------------------------------------------------------

	private record ProductSignals(boolean bought, boolean anyAdd, boolean anyRemove, boolean anyShown,
			Instant firstAddAt, Instant lastRemoveAt) {
	}

	private record Signals(Map<ProductType, ProductSignals> byType, List<Instant> paymentFailures) {

		ProductSignals forType(ProductType type) {
			return byType.getOrDefault(type, new ProductSignals(false, false, false, false, null, null));
		}

		/**
		 * Whether a payment failed while this product was in the basket. An unrelated failure from
		 * earlier in the journey must not get the blame for a product dropped for other reasons.
		 */
		boolean paymentFailedBetween(Instant from, Instant to) {
			if (from == null || to == null) {
				return false;
			}
			return paymentFailures.stream()
					.anyMatch(at -> !at.isBefore(from) && !at.isAfter(to));
		}
	}

	private static final class MutableProductSignals {
		private boolean anyAdd;
		private boolean anyRemove;
		private boolean anyShown;
		private Instant firstAddAt;
		private Instant lastRemoveAt;
	}
}
