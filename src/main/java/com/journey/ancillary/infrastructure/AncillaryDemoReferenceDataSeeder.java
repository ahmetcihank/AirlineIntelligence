package com.journey.ancillary.infrastructure;

import com.journey.ancillary.domain.RouteMeta;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Writes the demo's fare families, route classification and tracking date into whichever store is
 * active.
 *
 * <p>Runs after the journey seed (order 0) and before the bucket refresh (order 100): the
 * classification has to be in place before any outcome is computed, or every booking on a
 * bag-inclusive fare would be classified as a missed sale and the whole demo would read wrong.
 */
@Component
@Profile("demo")
@Order(50)
public class AncillaryDemoReferenceDataSeeder implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(AncillaryDemoReferenceDataSeeder.class);

	private final ObjectProvider<InMemoryAncillaryReferenceData> inMemoryReferenceData;
	private final ObjectProvider<JdbcTemplate> jdbcTemplate;

	public AncillaryDemoReferenceDataSeeder(
			ObjectProvider<InMemoryAncillaryReferenceData> inMemoryReferenceData,
			ObjectProvider<JdbcTemplate> jdbcTemplate) {
		this.inMemoryReferenceData = inMemoryReferenceData;
		this.jdbcTemplate = jdbcTemplate;
	}

	@Override
	public void run(ApplicationArguments args) {
		InMemoryAncillaryReferenceData inMemory = inMemoryReferenceData.getIfAvailable();
		if (inMemory != null) {
			seedInMemory(inMemory);
			return;
		}

		JdbcTemplate jdbc = jdbcTemplate.getIfAvailable();
		if (jdbc == null) {
			log.warn("Demo profile active but neither store is available; "
					+ "ancillary reference data not seeded");
			return;
		}
		seedDatabase(jdbc);
	}

	private void seedInMemory(InMemoryAncillaryReferenceData referenceData) {
		referenceData.clear();
		AncillaryDemoReferenceData.FARE_FAMILIES.forEach(fare -> referenceData.defineFareFamily(
				fare.name(), fare.includes().toArray(new com.journey.airlinejourney.domain.journeyevent.ProductType[0])));
		AncillaryDemoReferenceData.ROUTES.forEach(referenceData::defineRoute);
		referenceData.setOfferTrackingSince(AncillaryDemoReferenceData.OFFER_TRACKING_SINCE);
		log.info("Seeded ancillary reference data in memory: {} fare families, {} routes",
				AncillaryDemoReferenceData.FARE_FAMILIES.size(), AncillaryDemoReferenceData.ROUTES.size());
	}

	private void seedDatabase(JdbcTemplate jdbc) {
		// Cleared first so a restart reproduces the dataset rather than accumulating onto it.
		jdbc.update("DELETE FROM fare_family_includes");
		jdbc.update("DELETE FROM route_meta");

		AncillaryDemoReferenceData.FARE_FAMILIES.forEach(fare -> fare.includes().forEach(productType ->
				jdbc.update("INSERT INTO fare_family_includes (fare_family, product_type) VALUES (?, ?)",
						fare.name(), productType.name())));

		for (RouteMeta route : AncillaryDemoReferenceData.ROUTES) {
			jdbc.update("INSERT INTO route_meta (route, haul, market) VALUES (?, ?, ?)",
					route.route(), route.haul().name(), route.market().name());
		}

		jdbc.update("UPDATE app_config SET value = ? WHERE key = 'ancillary_offer_tracking_since'",
				AncillaryDemoReferenceData.OFFER_TRACKING_SINCE.toString());

		log.info("Seeded ancillary reference data in PostgreSQL: {} routes", AncillaryDemoReferenceData.ROUTES.size());
	}
}
