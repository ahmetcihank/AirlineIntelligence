package com.journey.ancillary.infrastructure;

import java.time.Clock;

import com.journey.airlinejourney.domain.journeyevent.JourneyEventHistoryRepository;
import com.journey.ancillary.domain.AncillaryBucketCalculator;
import com.journey.ancillary.domain.AncillaryBucketRefresher;
import com.journey.ancillary.domain.AncillaryBucketRepository;
import com.journey.ancillary.domain.AncillaryTrackingConfig;
import com.journey.ancillary.domain.FareFamilyCatalog;
import com.journey.ancillary.domain.JourneyProductOutcomeRepository;
import com.journey.ancillary.domain.RouteAncillaryInsightRepository;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Ancillary wiring for the default {@code inmemory} profile: no view, no schedule, buckets
 * computed per request straight from the event history.
 */
@Configuration
@Profile("inmemory")
class InMemoryAncillaryConfiguration {

	/**
	 * Fare families, route classification and the tracking date are one bean because they share a
	 * lifecycle: all reference data, all written once at startup, none derived from events.
	 *
	 * <p>Registered once under its own type; it implements all three ports, so injection by any of
	 * them resolves to this instance. Exposing it again behind three delegating beans would make
	 * each port ambiguous rather than available.
	 */
	@Bean
	InMemoryAncillaryReferenceData ancillaryReferenceData() {
		return new InMemoryAncillaryReferenceData();
	}

	@Bean
	JourneyProductOutcomeRepository journeyProductOutcomeRepository(
			JourneyEventHistoryRepository eventHistoryRepository, FareFamilyCatalog fareFamilyCatalog,
			AncillaryTrackingConfig trackingConfig) {
		return new InMemoryJourneyProductOutcomeRepository(eventHistoryRepository, fareFamilyCatalog,
				trackingConfig);
	}

	@Bean
	RouteAncillaryInsightRepository routeAncillaryInsightRepository() {
		return new InMemoryRouteAncillaryInsightRepository();
	}

	@Bean
	InMemoryAncillaryBucketRepository ancillaryBucketRepository(
			JourneyEventHistoryRepository eventHistoryRepository,
			AncillaryBucketCalculator calculator, FareFamilyCatalog fareFamilyCatalog,
			AncillaryTrackingConfig trackingConfig, Clock clock) {
		return new InMemoryAncillaryBucketRepository(eventHistoryRepository, calculator,
				fareFamilyCatalog, trackingConfig, clock);
	}

	@Bean
	AncillaryBucketRefresher ancillaryBucketRefresher(AncillaryBucketRepository repository, Clock clock) {
		return new InMemoryAncillaryBucketRefresher((InMemoryAncillaryBucketRepository) repository, clock);
	}
}
