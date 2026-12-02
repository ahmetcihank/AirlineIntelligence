package com.journey.ancillary.infrastructure;

import java.util.List;
import java.util.Map;

import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventHistoryRepository;
import com.journey.airlinejourney.domain.journeyevent.ProductType;
import com.journey.ancillary.domain.AncillaryOutcome;
import com.journey.ancillary.domain.AncillaryTrackingConfig;
import com.journey.ancillary.domain.FareFamilyCatalog;
import com.journey.ancillary.domain.JourneyOutcomeClassifier;
import com.journey.ancillary.domain.JourneyProductOutcomeRepository;

/**
 * Classifies the journey on the spot from its own history, using the same classifier the bucket
 * uses. One journey's events are a handful, so there is nothing to materialize.
 */
public class InMemoryJourneyProductOutcomeRepository implements JourneyProductOutcomeRepository {

	private final JourneyEventHistoryRepository eventHistoryRepository;
	private final FareFamilyCatalog fareFamilyCatalog;
	private final AncillaryTrackingConfig trackingConfig;
	private final JourneyOutcomeClassifier classifier = new JourneyOutcomeClassifier();

	public InMemoryJourneyProductOutcomeRepository(JourneyEventHistoryRepository eventHistoryRepository,
			FareFamilyCatalog fareFamilyCatalog, AncillaryTrackingConfig trackingConfig) {
		this.eventHistoryRepository = eventHistoryRepository;
		this.fareFamilyCatalog = fareFamilyCatalog;
		this.trackingConfig = trackingConfig;
	}

	@Override
	public Map<ProductType, AncillaryOutcome> findByJourneyId(String journeyId) {
		if (journeyId == null || journeyId.isBlank()) {
			return Map.of();
		}
		// The history port can only return "the most recent N overall", so the journey's events are
		// found by scanning the same demo-sized window the bucket repository scans rather than by
		// taking a small slice that might not reach back to this journey at all.
		List<JourneyEvent> events = eventHistoryRepository
				.findRecent(InMemoryAncillaryBucketRepository.EVENT_SCAN_LIMIT).stream()
				.filter(event -> journeyId.equals(event.journeyId()))
				.toList();
		return classifier.classify(events, fareFamilyCatalog, trackingConfig.offerTrackingSince());
	}
}
