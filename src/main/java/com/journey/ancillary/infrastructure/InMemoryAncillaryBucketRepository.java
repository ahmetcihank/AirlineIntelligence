package com.journey.ancillary.infrastructure;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventHistoryRepository;
import com.journey.ancillary.domain.AncillaryBucket;
import com.journey.ancillary.domain.AncillaryBucketCalculator;
import com.journey.ancillary.domain.AncillaryBucketRepository;
import com.journey.ancillary.domain.AncillaryTrackingConfig;
import com.journey.ancillary.domain.AttachRateQuery;
import com.journey.ancillary.domain.FareFamilyCatalog;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * In-memory adapter: there is no materialized view here, so the buckets are recomputed from the
 * event history on every request with the same {@link AncillaryBucketCalculator} that defines the
 * metric. At demo volumes (a few thousand events) that is a couple of milliseconds, which is why
 * there is no cache to invalidate and no staleness to reason about.
 *
 * <p>Because the numbers are computed on the spot, {@link #lastRefreshedAt()} is simply now.
 */
public class InMemoryAncillaryBucketRepository implements AncillaryBucketRepository {

	private static final Logger log = LoggerFactory.getLogger(InMemoryAncillaryBucketRepository.class);

	/**
	 * Upper bound on the events pulled from history per request. The in-memory profile is a
	 * development and demo store whose whole dataset sits well below this; the cap only exists so a
	 * surprisingly large store degrades loudly (see the warning below) instead of exhausting the
	 * heap. PostgreSQL never takes this path.
	 */
	static final int EVENT_SCAN_LIMIT = 200_000;

	private final JourneyEventHistoryRepository eventHistoryRepository;
	private final AncillaryBucketCalculator calculator;
	private final FareFamilyCatalog fareFamilyCatalog;
	private final AncillaryTrackingConfig trackingConfig;
	private final Clock clock;

	public InMemoryAncillaryBucketRepository(JourneyEventHistoryRepository eventHistoryRepository,
			AncillaryBucketCalculator calculator, FareFamilyCatalog fareFamilyCatalog,
			AncillaryTrackingConfig trackingConfig, Clock clock) {
		this.eventHistoryRepository = eventHistoryRepository;
		this.calculator = calculator;
		this.fareFamilyCatalog = fareFamilyCatalog;
		this.trackingConfig = trackingConfig;
		this.clock = clock;
	}

	@Override
	public List<AncillaryBucket> find(AttachRateQuery query) {
		if (query == null) {
			throw new IllegalArgumentException("query cannot be null");
		}
		return calculateAll().stream().filter(query::matches).toList();
	}

	@Override
	public Optional<Instant> lastRefreshedAt() {
		return Optional.of(clock.instant());
	}

	/** Package-private so the refresher can report the row count without duplicating the read. */
	List<AncillaryBucket> calculateAll() {
		List<JourneyEvent> events = eventHistoryRepository.findRecent(EVENT_SCAN_LIMIT);
		if (events.size() >= EVENT_SCAN_LIMIT) {
			// Truncating the stream would split journeys in half and silently understate attach
			// rates, so say so rather than quietly returning wrong numbers.
			log.warn("In-memory event history reached the {} event scan limit; ancillary buckets may be "
					+ "incomplete. Run the postgres profile for datasets of this size.", EVENT_SCAN_LIMIT);
		}
		return calculator.calculate(events, fareFamilyCatalog, trackingConfig.offerTrackingSince());
	}
}
