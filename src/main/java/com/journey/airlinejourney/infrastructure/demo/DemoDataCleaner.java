package com.journey.airlinejourney.infrastructure.demo;

/**
 * Removes previously seeded demo data before a fresh seeding run so that restarting the demo
 * application reproduces the same logical dataset instead of accumulating duplicates.
 *
 * <p>Implementations must only ever run under the {@code demo} profile.
 */
public interface DemoDataCleaner {

	void clear();
}
