package com.journey.ancillary.infrastructure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import com.journey.airlinejourney.domain.journeyevent.BookingCreated;
import com.journey.airlinejourney.domain.journeyevent.ChannelContext;
import com.journey.airlinejourney.domain.journeyevent.FlightContext;
import com.journey.airlinejourney.domain.journeyevent.FlightSearched;
import com.journey.airlinejourney.domain.journeyevent.ProductAddedToBasket;
import com.journey.airlinejourney.domain.journeyevent.ProductContext;
import com.journey.airlinejourney.domain.journeyevent.ProductType;
import com.journey.airlinejourney.domain.journeyevent.SalesChannel;
import com.journey.airlinejourney.infrastructure.persistence.jpa.JourneyEventJsonMapper;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.journey.demo.JourneyInsightsApplication;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Pins the JSON shape the materialized view reads.
 *
 * <p>{@code ancillary_daily_bucket} navigates the payload with literal paths
 * ({@code payload->'flightContext'->>'departureDate'} and friends) and casts the result. A change
 * in Jackson configuration or in a record's component name would not break any Java code — it
 * would quietly empty a column in the view. These assertions are that change's alarm.
 *
 * <p>The date assertion is the load-bearing one: the view casts {@code departureDate} with
 * {@code ::date}, which only works while Jackson writes it as an ISO string rather than as an
 * array of numbers.
 */
// JourneyInsightsApplication lives in com.journey.demo, which is not an ancestor package of this test, so
// the configuration class has to be named explicitly rather than discovered by walking upwards.
@SpringBootTest(classes = JourneyInsightsApplication.class)
class JourneyEventPayloadShapeTest {

	private static final LocalDate DEPARTURE = LocalDate.of(2026, 8, 15);
	private static final Instant AT = Instant.parse("2026-08-10T10:00:00Z");

	@Autowired
	private JourneyEventJsonMapper jsonMapper;

	@Autowired
	private ObjectMapper objectMapper;

	@Test
	void writesDepartureDateAsAnIsoStringTheViewCanCastToDate() {
		JsonNode payload = payloadOf(new FlightSearched("J1", "P1", flight(), channel(), AT, "e1", 1));

		JsonNode departureDate = payload.path("flightContext").path("departureDate");
		assertTrue(departureDate.isString(),
				"departureDate must serialize as a string; an array breaks the view's ::date cast");
		assertEquals("2026-08-15", departureDate.asString());
	}

	@Test
	void exposesTheFlightAndChannelPathsTheViewReads() {
		JsonNode payload = payloadOf(new FlightSearched("J1", "P1", flight(), channel(), AT, "e1", 1));

		assertEquals("IST", payload.path("flightContext").path("origin").asString());
		assertEquals("LHR", payload.path("flightContext").path("destination").asString());
		assertEquals("WEB", payload.path("channelContext").path("salesChannel").asString());
	}

	@Test
	void exposesTheProductPathsTheViewReads() {
		ProductContext bag = new ProductContext("bag-1", ProductType.BAG, "Checked bag",
				new BigDecimal("45.00"), "EUR");
		JsonNode payload = payloadOf(
				new ProductAddedToBasket("J1", "P1", bag, flight(), channel(), AT, "e2", 1));

		JsonNode product = payload.path("product");
		assertEquals("bag-1", product.path("productId").asString());
		assertEquals("BAG", product.path("productType").asString());
		assertEquals("EUR", product.path("currency").asString());
		// Compared by value, not by scale: the view casts this with ::numeric, which does not care
		// whether Jackson wrote 45.00 or 45.0 — only that it is a JSON number rather than a string.
		assertTrue(product.path("price").isNumber(), "price must be a JSON number for the ::numeric cast");
		assertEquals(0, new BigDecimal("45.00").compareTo(product.path("price").decimalValue()));
	}

	@Test
	void bookingCarriesItsFlightButNoBasket() {
		// The two assumptions the view's design rests on: the booking's flight is available, so a
		// journey's route can be resolved from it, and the basket is not, so net_basket has to be
		// derived from the add/remove events.
		JsonNode payload = payloadOf(new BookingCreated("J1", "P1", "BKG-1", flight(), channel(), AT, "e3", 1));

		assertEquals("IST", payload.path("flightContext").path("origin").asString());
		assertEquals("2026-08-15", payload.path("flightContext").path("departureDate").asString());
		assertTrue(payload.path("basket").isMissingNode(),
				"BookingCreated carries no basket; net_basket must be derived from add/remove events");
	}

	private JsonNode payloadOf(com.journey.airlinejourney.domain.journeyevent.JourneyEvent event) {
		return objectMapper.readTree(jsonMapper.toJson(event));
	}

	private FlightContext flight() {
		return new FlightContext("TK1001", "IST", "LHR", DEPARTURE);
	}

	private ChannelContext channel() {
		return new ChannelContext(SalesChannel.WEB);
	}
}
