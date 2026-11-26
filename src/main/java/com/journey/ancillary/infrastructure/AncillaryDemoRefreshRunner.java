package com.journey.ancillary.infrastructure;

import com.journey.ancillary.domain.AncillaryBucketRefresher;
import com.journey.ancillary.domain.RefreshResult;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Populates the bucket right after the demo seed has run, so a freshly started demo answers
 * {@code GET /ancillary/attach-rate} with data instead of an empty table for up to an hour.
 *
 * <p>Only relevant when the demo profile is layered on PostgreSQL: the in-memory profile computes
 * buckets per request and has nothing to populate. The {@code @Order} puts it after
 * {@code DemoDataInitializer}, which runs at order 0.
 */
@Component
@Profile("demo & postgres")
@Order(100)
public class AncillaryDemoRefreshRunner implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(AncillaryDemoRefreshRunner.class);

	private final AncillaryBucketRefresher refresher;

	public AncillaryDemoRefreshRunner(AncillaryBucketRefresher refresher) {
		this.refresher = refresher;
	}

	@Override
	public void run(ApplicationArguments args) {
		RefreshResult result = refresher.refresh();
		log.info("Ancillary bucket seeded for the demo: {} rows in {} ms",
				result.rowCount(), result.durationMs());
	}
}
