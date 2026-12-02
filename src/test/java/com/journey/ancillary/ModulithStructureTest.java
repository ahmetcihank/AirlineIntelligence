package com.journey.ancillary;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

/**
 * The ancillary module is a read-side consumer of the journey module's events and nothing more.
 *
 * <p>{@code verify()} enforces the {@code allowedDependencies} declared on the module: the only
 * journey types it may touch are those in the {@code journeyevent} named interface. Reaching for a
 * journey repository, service or entity fails here, which is what keeps the bucket layer from
 * quietly growing a write path into the journey aggregate.
 */
class ModulithStructureTest {

	// Derived from the package rather than the application class: JourneyInsightsApplication sits in
	// com.journey.demo, so bootstrapping from it would only ever see that one package.
	private final ApplicationModules modules = ApplicationModules.of("com.journey");

	@Test
	void modulesRespectTheirDeclaredDependencies() {
		modules.verify();
	}

	@Test
	void modulesAreDiscovered() {
		modules.forEach(module -> System.out.println(module.getDisplayName()));
	}
}
