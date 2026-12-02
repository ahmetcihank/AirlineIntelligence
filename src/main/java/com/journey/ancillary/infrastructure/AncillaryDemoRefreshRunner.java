package com.journey.ancillary.infrastructure;

import com.journey.ancillary.application.AncillaryRefreshService;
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
 * <p>Runs in both profiles. On PostgreSQL it rebuilds the views; in memory the buckets are
 * computed per request and the refresh is a no-op — but the route-level findings are derived here
 * either way, so the overview has something to show without waiting an hour for the first
 * scheduled run.
 *
 * <p>The {@code @Order} puts it after the journey seed (0) and the reference data (50): findings
 * derived before the fare families were in place would be wrong in a way nobody would notice.
 */
@Component
@Profile("demo")
@Order(100)
public class AncillaryDemoRefreshRunner implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(AncillaryDemoRefreshRunner.class);

	private final AncillaryRefreshService refreshService;

	public AncillaryDemoRefreshRunner(AncillaryRefreshService refreshService) {
		this.refreshService = refreshService;
	}

	@Override
	public void run(ApplicationArguments args) {
		RefreshResult result = refreshService.refresh();
		log.info("Ancillary bucket seeded for the demo: {} rows in {} ms",
				result.rowCount(), result.durationMs());
	}
}
