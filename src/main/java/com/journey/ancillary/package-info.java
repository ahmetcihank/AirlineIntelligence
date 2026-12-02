/**
 * Ancillary attach-rate bucket layer: a read-only view over the journey event history that answers
 * "what share of bookings on this route, this many days before departure, took this product".
 *
 * <p>The module owns no write path. It never updates a counter and never reacts to ingest; it
 * derives everything from the event history, which remains the single source of truth. A wrong
 * number is therefore always fixed by recomputing, never by patching state.
 *
 * <p>The journey module is depended on in exactly two ways: its event vocabulary (the event
 * records and the {@code ProductType} / {@code SalesChannel} enums), and the SPI it publishes for
 * read models to put their own numbers on journey and overview responses. Journey repositories,
 * services and entities are off limits, which is what the declared {@code allowedDependencies}
 * enforces.
 */
@org.springframework.modulith.ApplicationModule(
		displayName = "Ancillary Attach Rate",
		allowedDependencies = { "airlinejourney :: journeyevent", "airlinejourney :: spi" })
package com.journey.ancillary;
