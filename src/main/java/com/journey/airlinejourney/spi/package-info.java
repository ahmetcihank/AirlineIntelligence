/**
 * Outbound ports the journey module publishes for other modules to implement.
 *
 * <p>Read models downstream of the journey engine — the ancillary bucket, and whatever comes after
 * it — need to put their own numbers on journey and overview responses. Letting the journey module
 * call them directly would close a dependency cycle, so the direction is inverted: the journey
 * module declares what it would like to be told, and whoever can answer registers a bean.
 *
 * <p>Everything crossing this boundary is primitives and strings on purpose. A richer type would
 * have to live in one module or the other, which is precisely the coupling the SPI exists to
 * avoid. No implementation is required: with nobody registered, the fields are simply absent.
 */
@org.springframework.modulith.NamedInterface("spi")
package com.journey.airlinejourney.spi;
