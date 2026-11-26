package com.journey.ancillary.infrastructure;

import java.time.Clock;

import com.journey.airlinejourney.domain.journeyevent.JourneyEventHistoryRepository;
import com.journey.ancillary.domain.AncillaryBucketCalculator;
import com.journey.ancillary.domain.AncillaryBucketRefresher;
import com.journey.ancillary.domain.AncillaryBucketRepository;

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

	@Bean
	InMemoryAncillaryBucketRepository ancillaryBucketRepository(
			JourneyEventHistoryRepository eventHistoryRepository,
			AncillaryBucketCalculator calculator, Clock clock) {
		return new InMemoryAncillaryBucketRepository(eventHistoryRepository, calculator, clock);
	}

	@Bean
	AncillaryBucketRefresher ancillaryBucketRefresher(AncillaryBucketRepository repository, Clock clock) {
		return new InMemoryAncillaryBucketRefresher((InMemoryAncillaryBucketRepository) repository, clock);
	}
}
