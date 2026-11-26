/**
 * The journey engine: event ingest, the journey aggregate, and everything derived from it —
 * signals, insights, suggested actions and flight-level retail insights.
 *
 * <p>Its event vocabulary is published as the {@code journeyevent} named interface so that read-
 * side modules can consume events without reaching into repositories, services or entities. Every
 * other package here is internal to this module.
 */
@org.springframework.modulith.ApplicationModule(displayName = "Airline Journey")
package com.journey.airlinejourney;
