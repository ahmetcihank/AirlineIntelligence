package com.journey.airlinejourney.application;

import java.util.List;
import java.util.Map;

import com.journey.airlinejourney.domain.action.SuggestedAction;
import com.journey.airlinejourney.domain.insight.JourneyInsight;
import com.journey.airlinejourney.domain.journey.Journey;
import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;
import com.journey.airlinejourney.domain.signal.JourneySignal;

/**
 * Application-layer read model for the Journey detail screen. Composes already-persisted records
 * from the repositories that own each piece of data; it derives nothing and adds no behaviour to the
 * {@link Journey} aggregate — the aggregate is carried as-is so its persisted state and context are
 * not duplicated here. The delivery tier maps this to the HTTP response DTOs, so this type
 * deliberately depends only on domain types — never on REST DTOs.
 *
 * <p>{@code ancillaryOutcomes} comes from whichever module can answer the journey module's SPI,
 * and is empty when nothing can — either no read model is registered, or this journey never
 * booked and so has no ancillary outcome to report.
 *
 * <p>All four collections are non-null and empty when nothing is persisted. Note that insights
 * without a flight key are never persisted by either repository adapter, so {@code insights} can be
 * empty for a journey whose derivation did run.
 */
public record JourneyDetail(
		Journey journey,
		List<JourneyEvent> events,
		List<JourneySignal> signals,
		List<JourneyInsight> insights,
		List<SuggestedAction> suggestedActions,
		Map<String, String> ancillaryOutcomes
) {

	public JourneyDetail(Journey journey, List<JourneyEvent> events, List<JourneySignal> signals,
			List<JourneyInsight> insights, List<SuggestedAction> suggestedActions) {
		this(journey, events, signals, insights, suggestedActions, Map.of());
	}

	public JourneyDetail {
		if (journey == null) {
			throw new IllegalArgumentException("journey cannot be null");
		}
		ancillaryOutcomes = ancillaryOutcomes == null ? Map.of() : Map.copyOf(ancillaryOutcomes);
		events = events == null ? List.of() : List.copyOf(events);
		signals = signals == null ? List.of() : List.copyOf(signals);
		insights = insights == null ? List.of() : List.copyOf(insights);
		suggestedActions = suggestedActions == null ? List.of() : List.copyOf(suggestedActions);
	}
}
