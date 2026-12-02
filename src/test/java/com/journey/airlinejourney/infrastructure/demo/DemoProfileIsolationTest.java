package com.journey.airlinejourney.infrastructure.demo;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.journey.demo.JourneyInsightsApplication;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;

/**
 * Guards profile isolation: outside the {@code demo} profile none of the demo seeding infrastructure
 * is instantiated, so a normal application start can never seed demo data.
 */
@SpringBootTest(classes = JourneyInsightsApplication.class)
@ActiveProfiles("inmemory")
class DemoProfileIsolationTest {

	@Autowired
	private ApplicationContext context;

	@Test
	void demoSeedingBeansAreAbsentOutsideTheDemoProfile() {
		assertEquals(0, context.getBeanNamesForType(DemoDataInitializer.class).length);
		assertEquals(0, context.getBeanNamesForType(DemoDataGenerator.class).length);
		assertEquals(0, context.getBeanNamesForType(DemoScenarioFactory.class).length);
		assertEquals(0, context.getBeanNamesForType(DemoDataCleaner.class).length);
	}
}
