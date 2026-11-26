/**
 * The published event vocabulary of the journey module: the sealed {@code JourneyEvent} hierarchy,
 * its context records and the {@code ProductType} / {@code SalesChannel} enums, plus the history
 * read port.
 *
 * <p>This is the journey module's only outward-facing surface. It is deliberately data and a read
 * port, nothing else: a consumer can describe what happened without being able to change it.
 */
@org.springframework.modulith.NamedInterface("journeyevent")
package com.journey.airlinejourney.domain.journeyevent;
