package com.journey.ancillary.infrastructure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.journey.airlinejourney.domain.journeyevent.AncillaryOfferShown;
import com.journey.airlinejourney.domain.journeyevent.BookingCreated;
import com.journey.airlinejourney.domain.journeyevent.ChannelContext;
import com.journey.airlinejourney.domain.journeyevent.FlightContext;
import com.journey.airlinejourney.domain.journeyevent.FlightSearched;
import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventHistoryRepository;
import com.journey.airlinejourney.domain.journeyevent.OfferContext;
import com.journey.airlinejourney.domain.journeyevent.OfferPlacement;
import com.journey.airlinejourney.domain.journeyevent.OfferViewed;
import com.journey.airlinejourney.domain.journeyevent.PaymentFailed;
import com.journey.airlinejourney.domain.journeyevent.ProductAddedToBasket;
import com.journey.airlinejourney.domain.journeyevent.ProductContext;
import com.journey.airlinejourney.domain.journeyevent.ProductRemovedFromBasket;
import com.journey.airlinejourney.domain.journeyevent.ProductType;
import com.journey.airlinejourney.domain.journeyevent.SalesChannel;
import com.journey.airlinejourney.infrastructure.persistence.jpa.AbstractPostgresIntegrationTest;
import com.journey.ancillary.domain.AncillaryBucketRefresher;
import com.journey.ancillary.domain.AncillaryOutcome;
import com.journey.ancillary.domain.FareFamilyCatalog;
import com.journey.ancillary.domain.JourneyOutcomeClassifier;
import com.journey.ancillary.domain.JourneyProductOutcomeRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * {@code journey_product_outcome} and {@link JourneyOutcomeClassifier} must label the same journey
 * the same way.
 *
 * <p>The classification order is the product definition, written out twice — once as CASE arms,
 * once as Java branches. Nothing else can catch the two drifting apart: both will keep producing
 * valid-looking labels, and the only symptom is a recommendation that quietly stops matching what
 * the passengers actually did.
 *
 * <p>Requires a running Docker daemon.
 */
class JourneyProductOutcomeParityTest extends AbstractPostgresIntegrationTest {

	private static final LocalDate DEPARTURE = LocalDate.of(2026, 8, 15);
	private static final FlightContext FLIGHT = new FlightContext("TK1001", "IST", "LHR", DEPARTURE);
	private static final Instant TRACKING_SINCE = Instant.parse("2026-06-16T00:00:00Z");

	@Autowired
	private JourneyEventHistoryRepository eventHistoryRepository;
	@Autowired
	private JourneyProductOutcomeRepository outcomeRepository;
	@Autowired
	private AncillaryBucketRefresher refresher;
	@Autowired
	private JdbcTemplate jdbcTemplate;

	private final JourneyOutcomeClassifier classifier = new JourneyOutcomeClassifier();

	@BeforeEach
	void resetDatabase() {
		jdbcTemplate.execute("TRUNCATE TABLE journey, journey_event_history, journey_signal, "
				+ "journey_insight, suggested_action, flight_retail_insight, processed_journey_event");
		jdbcTemplate.update("DELETE FROM fare_family_includes");
		jdbcTemplate.update("INSERT INTO fare_family_includes (fare_family, product_type) VALUES (?, ?)",
				"FLEX", ProductType.BAG.name());
		jdbcTemplate.update("UPDATE app_config SET value = ? WHERE key = 'ancillary_offer_tracking_since'",
				TRACKING_SINCE.toString());
	}

	@Test
	void theViewAndTheClassifierAgreeOnEveryJourney() {
		Map<String, List<JourneyEvent>> journeys = scenario();
		journeys.values().forEach(events -> events.forEach(eventHistoryRepository::append));

		// The view resolves the fare family from the journey projection, which only exists once the
		// aggregate has been written; these events go straight to history, so write it by hand.
		journeys.forEach((journeyId, events) -> insertJourneyProjection(journeyId, fareFamilyOf(events)));

		refresher.refresh();

		assertFalse(journeys.isEmpty());
		journeys.forEach((journeyId, events) -> {
			Map<ProductType, AncillaryOutcome> fromView = outcomeRepository.findByJourneyId(journeyId);
			Map<ProductType, AncillaryOutcome> fromClassifier =
					classifier.classify(events, flexIncludesBag(), TRACKING_SINCE);
			assertEquals(fromClassifier, fromView, () -> "disagreement on " + journeyId);
		});
	}

	// --- Scenario ---------------------------------------------------------------------------------

	/** One journey per outcome, plus the orderings that decide between them. */
	private Map<String, List<JourneyEvent>> scenario() {
		Map<String, List<JourneyEvent>> journeys = new LinkedHashMap<>();

		journeys.put("J-bought", journey("J-bought", "BASIC", at(0))
				.offerShown().add("bag-1").book().events());
		journeys.put("J-included", journey("J-included", "FLEX", at(0)).book().events());
		journeys.put("J-added-removed", journey("J-added-removed", "BASIC", at(0))
				.offerShown().add("bag-1").remove("bag-1").book().events());
		journeys.put("J-pay-fail", journey("J-pay-fail", "BASIC", at(0))
				.offerShown().add("bag-1").paymentFailed().remove("bag-1").book().events());
		journeys.put("J-pay-fail-early", journey("J-pay-fail-early", "BASIC", at(0))
				.paymentFailed().offerShown().add("bag-1").remove("bag-1").book().events());
		journeys.put("J-shown", journey("J-shown", "BASIC", at(0)).offerShown().book().events());
		journeys.put("J-not-shown", journey("J-not-shown", "BASIC", at(0)).book().events());
		journeys.put("J-untracked", journey("J-untracked", "BASIC",
				Instant.parse("2026-06-01T09:00:00Z")).book().events());
		journeys.put("J-two-bags", journey("J-two-bags", "BASIC", at(0))
				.offerShown().add("bag-1").add("bag-2").remove("bag-1").book().events());
		journeys.put("J-no-booking", journey("J-no-booking", "BASIC", at(0))
				.offerShown().add("bag-1").events());

		return journeys;
	}

	private String fareFamilyOf(List<JourneyEvent> events) {
		return events.stream()
				.map(event -> event.optionalOfferContext().flatMap(OfferContext::fareFamily).orElse(null))
				.filter(java.util.Objects::nonNull)
				.reduce((first, second) -> second)
				.orElse(null);
	}

	private void insertJourneyProjection(String journeyId, String fareFamily) {
		jdbcTemplate.update("""
				INSERT INTO journey (journey_id, passenger_id, started_at, current_stage, basket_status,
				                     payment_status, booking_status, updated_at, fare_family)
				VALUES (?, ?, ?, 'BOOKED', 'HAS_ITEMS', 'NOT_STARTED', 'BOOKED', ?, ?)""",
				journeyId, "P-" + journeyId, java.sql.Timestamp.from(at(0)),
				java.sql.Timestamp.from(at(0)), fareFamily);
	}

	private FareFamilyCatalog flexIncludesBag() {
		return new FareFamilyCatalog() {

			@Override
			public boolean includes(String fareFamily, ProductType productType) {
				return "FLEX".equals(fareFamily) && productType == ProductType.BAG;
			}

			@Override
			public boolean isEmpty() {
				return false;
			}
		};
	}

	private static Instant at(int step) {
		return Instant.parse("2026-08-10T10:00:00Z").plusSeconds(step * 60L);
	}

	private JourneyBuilder journey(String journeyId, String fareFamily, Instant start) {
		return new JourneyBuilder(journeyId, fareFamily, start);
	}

	private static final class JourneyBuilder {

		private final List<JourneyEvent> events = new ArrayList<>();
		private final String journeyId;
		private final String passengerId;
		private final String fareFamily;
		private final Instant start;
		private int step;

		JourneyBuilder(String journeyId, String fareFamily, Instant start) {
			this.journeyId = journeyId;
			this.passengerId = "P-" + journeyId;
			this.fareFamily = fareFamily;
			this.start = start;
			events.add(new FlightSearched(journeyId, passengerId, FLIGHT, web(), at(step++),
					id("search"), 1));
			events.add(new OfferViewed(journeyId, passengerId, offer(), FLIGHT, web(), at(step++),
					id("offer"), 1));
		}

		JourneyBuilder offerShown() {
			events.add(new AncillaryOfferShown(journeyId, passengerId, bag("bag-1"),
					OfferPlacement.CHECKOUT, FLIGHT, web(), at(step++), id("shown"), 1));
			return this;
		}

		JourneyBuilder add(String productId) {
			events.add(new ProductAddedToBasket(journeyId, passengerId, bag(productId), FLIGHT, web(),
					at(step++), id("add-" + productId), 1));
			return this;
		}

		JourneyBuilder remove(String productId) {
			events.add(new ProductRemovedFromBasket(journeyId, passengerId, bag(productId), FLIGHT, web(),
					at(step++), id("remove-" + productId), 1));
			return this;
		}

		JourneyBuilder paymentFailed() {
			events.add(new PaymentFailed(journeyId, passengerId, "CARD_DECLINED", FLIGHT, web(),
					at(step++), id("payfail"), 1));
			return this;
		}

		JourneyBuilder book() {
			events.add(new BookingCreated(journeyId, passengerId, "BKG-" + journeyId, offer(), FLIGHT,
					web(), at(step++), id("booking"), 1));
			return this;
		}

		List<JourneyEvent> events() {
			return List.copyOf(events);
		}

		private Instant at(int offset) {
			return start.plusSeconds(offset * 60L);
		}

		private String id(String suffix) {
			return journeyId + "-" + suffix;
		}

		private OfferContext offer() {
			return new OfferContext("offer-" + journeyId, Optional.ofNullable(fareFamily),
					Optional.of("ECONOMY"), new BigDecimal("199.99"), "EUR");
		}

		private static ProductContext bag(String productId) {
			return new ProductContext(productId, ProductType.BAG, "Checked bag 23kg",
					new BigDecimal("45.00"), "EUR");
		}

		private static ChannelContext web() {
			return new ChannelContext(SalesChannel.WEB);
		}
	}
}
