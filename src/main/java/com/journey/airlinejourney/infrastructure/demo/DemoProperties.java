package com.journey.airlinejourney.infrastructure.demo;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Configuration for the deterministic demo data seeding mechanism. Only bound under the
 * {@code demo} profile.
 *
 * <pre>
 * demo.seed-data=true   # allows auto-seeding to be disabled while still using the demo profile
 * demo.seed=42          # makes generated ids, ordering and timestamps reproducible
 * </pre>
 */
@Component
@Profile("demo")
@ConfigurationProperties(prefix = "demo")
public class DemoProperties {

	/** When false the {@link DemoDataInitializer} skips seeding even under the demo profile. */
	private boolean seedData = true;

	/** Seed used to make generated journeys, event ordering and timestamps reproducible. */
	private long seed = 42L;

	/**
	 * When ANCILLARY_OFFER_SHOWN starts being produced in the generated history. Journeys that
	 * book before it emit no offer event at all, which is what a real deployment looks like before
	 * the instrumentation shipped — and what makes the UNTRACKED bucket on screen mean something
	 * rather than being a label with no data behind it.
	 */
	private java.time.Instant ancillaryOfferTrackingSince = java.time.Instant.parse("2026-06-16T00:00:00Z");

	public boolean isSeedData() {
		return seedData;
	}

	public void setSeedData(boolean seedData) {
		this.seedData = seedData;
	}

	public long getSeed() {
		return seed;
	}

	public void setSeed(long seed) {
		this.seed = seed;
	}

	public java.time.Instant getAncillaryOfferTrackingSince() {
		return ancillaryOfferTrackingSince;
	}

	public void setAncillaryOfferTrackingSince(java.time.Instant ancillaryOfferTrackingSince) {
		this.ancillaryOfferTrackingSince = ancillaryOfferTrackingSince;
	}
}
