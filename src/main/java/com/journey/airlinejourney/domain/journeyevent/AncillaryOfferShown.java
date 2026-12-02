package com.journey.airlinejourney.domain.journeyevent;

import java.time.Instant;
import java.util.Optional;

/**
 * An ancillary was displayed to the passenger.
 *
 * <p>The event that separates "did not want it" from "never saw it". Without it every booking
 * without a bag looks the same, and the two call for opposite responses: one is a pricing or
 * presentation problem, the other is a missing placement.
 *
 * <p>It is a pure observation: it moves no journey stage, derives no signal and raises no insight.
 * It is written to history and read by the ancillary outcome classifier, nothing else.
 *
 * <p>May arrive several times for the same product in one journey — a page refresh re-renders the
 * card. Outcome classification asks only whether at least one exists, so repeats are harmless and
 * are not deduplicated beyond the usual {@code eventId} uniqueness.
 */
public record AncillaryOfferShown(
		String journeyId,
		String passengerId,
		ProductContext product,
		OfferPlacement placement,
		FlightContext flightContext,
		ChannelContext channelContext,
		Instant occurredAt,
		String eventId,
		int eventVersion
) implements JourneyEvent {

	public AncillaryOfferShown(String journeyId, String passengerId, ProductContext product,
			OfferPlacement placement, Instant occurredAt) {
		this(journeyId, passengerId, product, placement, null, null, occurredAt,
				JourneyEventIdentity.newEventId(), 1);
	}

	public AncillaryOfferShown {
		JourneyEventIdentity.validate(eventId, eventVersion, passengerId, journeyId, occurredAt);
		placement = placement == null ? OfferPlacement.UNKNOWN : placement;
	}

	@Override
	public JourneyEventType type() {
		return JourneyEventType.ANCILLARY_OFFER_SHOWN;
	}

	@Override
	public Optional<FlightContext> optionalFlightContext() {
		return Optional.ofNullable(flightContext);
	}

	@Override
	public Optional<ProductContext> optionalProductContext() {
		return Optional.ofNullable(product);
	}

	@Override
	public Optional<ChannelContext> optionalChannelContext() {
		return Optional.ofNullable(channelContext);
	}
}
