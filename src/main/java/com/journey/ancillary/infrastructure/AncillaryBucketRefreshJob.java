package com.journey.ancillary.infrastructure;

import com.journey.ancillary.application.AncillaryRefreshService;
import com.journey.ancillary.domain.RefreshResult;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Hourly bucket refresh.
 *
 * <p>Hourly is enough because the metric is a daily bucket: in the worst case today's row is up to
 * an hour short, and the {@code asOf} field on every response says so. Minute 7 rather than minute
 * 0 keeps it clear of the pile-up of jobs that everybody schedules on the hour.
 *
 * <p>Ingest knows nothing about any of this: no event path triggers a refresh.
 */
public class AncillaryBucketRefreshJob {

	private static final Logger log = LoggerFactory.getLogger(AncillaryBucketRefreshJob.class);

	private final AncillaryRefreshService refreshService;

	public AncillaryBucketRefreshJob(AncillaryRefreshService refreshService) {
		this.refreshService = refreshService;
	}

	@Scheduled(cron = "0 7 * * * *")
	public void refresh() {
		try {
			RefreshResult result = refreshService.refresh();
			log.debug("Scheduled ancillary bucket refresh completed at {} ({} rows)",
					result.refreshedAt(), result.rowCount());
		}
		catch (RuntimeException ex) {
			// A failed refresh leaves the previous data in place and the next run will try again;
			// letting the exception escape would silently cancel the schedule.
			log.error("Scheduled ancillary bucket refresh failed", ex);
		}
	}
}
