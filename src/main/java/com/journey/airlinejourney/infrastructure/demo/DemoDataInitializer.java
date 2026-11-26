package com.journey.airlinejourney.infrastructure.demo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Startup hook that seeds deterministic demo data when the {@code demo} profile is active and
 * {@code demo.seed-data=true}. It contains no journey business logic: it only orchestrates the
 * cleaner, the scenario factory and the generator, and drives every event through the real
 * {@link com.journey.airlinejourney.application.JourneyEventProcessingService} pipeline (inside
 * {@link DemoDataGenerator}). Derived signals, insights, actions and flight-level insights remain
 * the responsibility of the production pipeline.
 */
@Component
@Profile("demo")
// Explicit so that runners which need a seeded dataset (the ancillary bucket refresh) can order
// themselves after this one instead of relying on bean registration order.
@Order(0)
public class DemoDataInitializer implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(DemoDataInitializer.class);

	private final DemoProperties properties;
	private final DemoDataCleaner cleaner;
	private final DemoScenarioFactory scenarioFactory;
	private final DemoDataGenerator generator;

	public DemoDataInitializer(DemoProperties properties, DemoDataCleaner cleaner,
			DemoScenarioFactory scenarioFactory, DemoDataGenerator generator) {
		this.properties = properties;
		this.cleaner = cleaner;
		this.scenarioFactory = scenarioFactory;
		this.generator = generator;
	}

	@Override
	public void run(ApplicationArguments args) {
		if (!properties.isSeedData()) {
			log.info("Demo profile active but demo.seed-data=false; skipping demo data seeding");
			return;
		}

		log.info("Demo data seeding started (seed={})", properties.getSeed());
		cleaner.clear();

		int total = 0;
		for (DemoScenario scenario : scenarioFactory.createDefaultScenarios()) {
			int generated = generator.generate(scenario);
			total += generated;
			log.info("Scenario: {} | Flight: {} {} → {} | Journeys generated: {}",
					scenario.scenarioName(), scenario.flightNumber(),
					scenario.flightContext().origin(), scenario.flightContext().destination(), generated);
		}

		log.info("Demo data seeding completed. Total journeys: {}", total);
	}
}
