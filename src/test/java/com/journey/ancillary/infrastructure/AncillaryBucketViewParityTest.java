package com.journey.ancillary.infrastructure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import com.journey.airlinejourney.domain.journeyevent.BookingCreated;
import com.journey.airlinejourney.domain.journeyevent.ChannelContext;
import com.journey.airlinejourney.domain.journeyevent.FlightContext;
import com.journey.airlinejourney.domain.journeyevent.FlightSearched;
import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventHistoryRepository;
import com.journey.airlinejourney.domain.journeyevent.ProductAddedToBasket;
import com.journey.airlinejourney.domain.journeyevent.ProductContext;
import com.journey.airlinejourney.domain.journeyevent.ProductRemovedFromBasket;
import com.journey.airlinejourney.domain.journeyevent.ProductType;
import com.journey.airlinejourney.domain.journeyevent.SalesChannel;
import com.journey.ancillary.domain.AncillaryBucket;
import com.journey.ancillary.domain.AncillaryBucketCalculator;
import com.journey.ancillary.domain.AncillaryBucketRefresher;
import com.journey.ancillary.domain.AncillaryBucketRepository;
import com.journey.ancillary.domain.AttachRateGrouping;
import com.journey.ancillary.domain.AttachRateQuery;
import com.journey.demo.DemoApplication;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * The load-bearing test of the bucket layer: {@code ancillary_daily_bucket} and
 * {@link AncillaryBucketCalculator} must produce identical rows for identical events.
 *
 * <p>The SQL and the Java are two expressions of one definition, and there is no other practical
 * way to catch a logic error in a hundred lines of CTEs — unit-testing the view against
 * hand-computed numbers would just be writing the same mistake twice. The calculator is the
 * reference; this test is what lets the view be trusted. <strong>Do not trust a change to the view
 * that has not been through here.</strong>
 *
 * <p>Requires a running Docker daemon.
 */
@SpringBootTest(classes = DemoApplication.class)
@ActiveProfiles("postgres")
class AncillaryBucketViewParityTest {

	static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

	static {
		POSTGRES.start();
	}

	@DynamicPropertySource
	static void datasourceProperties(DynamicPropertyRegistry registry) {
		registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
		registry.add("spring.datasource.username", POSTGRES::getUsername);
		registry.add("spring.datasource.password", POSTGRES::getPassword);
	}

	private static final LocalDate DEPARTURE = LocalDate.of(2026, 8, 15);
	private static final FlightContext IST_LHR = new FlightContext("TK1001", "IST", "LHR", DEPARTURE);
	private static final FlightContext IST_AMS = new FlightContext("TK3003", "IST", "AMS", DEPARTURE);

	@Autowired
	private JourneyEventHistoryRepository eventHistoryRepository;
	@Autowired
	private AncillaryBucketRepository bucketRepository;
	@Autowired
	private AncillaryBucketRefresher refresher;
	@Autowired
	private JdbcTemplate jdbcTemplate;

	private final AncillaryBucketCalculator calculator = new AncillaryBucketCalculator();

	@BeforeEach
	void resetHistory() {
		jdbcTemplate.execute("TRUNCATE TABLE journey, journey_event_history, journey_signal, "
				+ "journey_insight, suggested_action, flight_retail_insight, processed_journey_event");
	}

	@Test
	void viewAndCalculatorAgreeOnEveryRow() {
		List<JourneyEvent> events = scenario();
		events.forEach(eventHistoryRepository::append);
		refresher.refresh();

		List<AncillaryBucket> fromView = bucketRepository.find(wideOpenQuery());
		List<AncillaryBucket> fromCalculator = calculator.calculate(events);

		assertFalse(fromView.isEmpty(), "the view produced no rows at all");
		assertParity(fromCalculator, fromView);
	}

	@Test
	void anEmptyHistoryProducesAnEmptyView() {
		refresher.refresh();

		assertTrue(bucketRepository.find(wideOpenQuery()).isEmpty());
	}

	@Test
	void aReplayedEventIsCountedOnceByBothImplementations() {
		ProductContext bag = product("bag-1", ProductType.BAG, "45.00");
		JourneyEvent add = new ProductAddedToBasket("J-dup", "P-dup", bag, IST_LHR, web(),
				at("2026-08-10T10:01:00Z"), "evt-dup", 1);

		List<JourneyEvent> events = new ArrayList<>(List.of(
				search("J-dup", "P-dup", IST_LHR, web(), "2026-08-10T10:00:00Z"),
				add,
				booking("J-dup", "P-dup", IST_LHR, web(), "2026-08-10T10:02:00Z")));
		events.forEach(eventHistoryRepository::append);

		// The unique index added in V3 rejects the replay outright; the view's DISTINCT ON is the
		// belt to that braces, covering rows written before the index existed.
		assertTrue(insertDuplicateFails(add), "V3 must reject a duplicate event_id");

		refresher.refresh();
		assertParity(calculator.calculate(events), bucketRepository.find(wideOpenQuery()));
	}

	// --- scenario -----------------------------------------------------------------------------

	/**
	 * Deliberately covers the cases where the two implementations could plausibly disagree:
	 * add-remove-book, a booking with no ancillary, a search that never booked, a journey that
	 * shopped two routes, a post-booking add, two units of one product type and a second channel.
	 */
	private List<JourneyEvent> scenario() {
		List<JourneyEvent> events = new ArrayList<>();

		// J1: books a bag. The plain attach.
		events.add(search("J1", "P1", IST_LHR, web(), "2026-08-10T10:00:00Z"));
		events.add(add("J1", "P1", IST_LHR, web(), "bag-1", ProductType.BAG, "45.00", "2026-08-10T10:01:00Z"));
		events.add(booking("J1", "P1", IST_LHR, web(), "2026-08-10T10:02:00Z"));

		// J2: adds then removes the bag. Not an attach, but the events still count.
		events.add(search("J2", "P2", IST_LHR, web(), "2026-08-10T11:00:00Z"));
		events.add(add("J2", "P2", IST_LHR, web(), "bag-2", ProductType.BAG, "45.00", "2026-08-10T11:01:00Z"));
		events.add(remove("J2", "P2", IST_LHR, web(), "bag-2", ProductType.BAG, "45.00", "2026-08-10T11:02:00Z"));
		events.add(booking("J2", "P2", IST_LHR, web(), "2026-08-10T11:03:00Z"));

		// J3: books with no ancillary at all.
		events.add(search("J3", "P3", IST_LHR, mobile(), "2026-08-10T12:00:00Z"));
		events.add(booking("J3", "P3", IST_LHR, mobile(), "2026-08-10T12:02:00Z"));

		// J4: searches and walks away. Searches count, bookings do not.
		events.add(search("J4", "P4", IST_LHR, web(), "2026-08-11T09:00:00Z"));

		// J5: shops two routes, books the second. Only IST-AMS may be credited.
		events.add(search("J5", "P5", IST_LHR, web(), "2026-08-12T09:00:00Z"));
		events.add(search("J5", "P5", IST_AMS, web(), "2026-08-12T09:05:00Z"));
		events.add(add("J5", "P5", IST_AMS, web(), "seat-5", ProductType.SEAT, "22.00", "2026-08-12T09:06:00Z"));
		events.add(booking("J5", "P5", IST_AMS, web(), "2026-08-12T09:07:00Z"));

		// J6: two bags on one booking — one attach, two units.
		events.add(search("J6", "P6", IST_AMS, mobile(), "2026-08-13T09:00:00Z"));
		events.add(add("J6", "P6", IST_AMS, mobile(), "bag-6a", ProductType.BAG, "55.00", "2026-08-13T09:01:00Z"));
		events.add(add("J6", "P6", IST_AMS, mobile(), "bag-6b", ProductType.BAG, "55.00", "2026-08-13T09:02:00Z"));
		events.add(booking("J6", "P6", IST_AMS, mobile(), "2026-08-13T09:03:00Z"));

		// J7: buys after booking. Out of scope for attach, still a basket add.
		events.add(search("J7", "P7", IST_LHR, web(), "2026-08-14T09:00:00Z"));
		events.add(booking("J7", "P7", IST_LHR, web(), "2026-08-14T09:01:00Z"));
		events.add(add("J7", "P7", IST_LHR, web(), "meal-7", ProductType.MEAL, "15.00", "2026-08-14T09:30:00Z"));

		// J8: a basket with no channel anywhere, to exercise the UNKNOWN fallback.
		events.add(new FlightSearched("J8", "P8", IST_LHR, null, at("2026-08-14T10:00:00Z"), "evt-J8-1", 1));
		events.add(new ProductAddedToBasket("J8", "P8", product("seat-8", ProductType.SEAT, "12.00"),
				IST_LHR, null, at("2026-08-14T10:01:00Z"), "evt-J8-2", 1));
		events.add(new BookingCreated("J8", "P8", "BKG-J8", IST_LHR, null,
				at("2026-08-14T10:02:00Z"), "evt-J8-3", 1));

		return events;
	}

	// --- parity assertion ---------------------------------------------------------------------

	/** Prints every differing row side by side, so a mismatch names itself instead of just failing. */
	private void assertParity(List<AncillaryBucket> expected, List<AncillaryBucket> actual) {
		Map<String, AncillaryBucket> expectedByKey = indexByKey(expected);
		Map<String, AncillaryBucket> actualByKey = indexByKey(actual);

		Set<String> onlyInCalculator = new TreeSet<>(expectedByKey.keySet());
		onlyInCalculator.removeAll(actualByKey.keySet());
		Set<String> onlyInView = new TreeSet<>(actualByKey.keySet());
		onlyInView.removeAll(expectedByKey.keySet());

		List<String> differences = new ArrayList<>();
		onlyInCalculator.forEach(key -> differences.add("missing from view:       " + key));
		onlyInView.forEach(key -> differences.add("unexpected in view:      " + key));

		for (String key : new TreeSet<>(expectedByKey.keySet())) {
			AncillaryBucket calculated = expectedByKey.get(key);
			AncillaryBucket viewed = actualByKey.get(key);
			if (viewed == null) {
				continue;
			}
			String calculatedValues = values(calculated);
			String viewedValues = values(viewed);
			if (!calculatedValues.equals(viewedValues)) {
				differences.add(key + System.lineSeparator()
						+ "    calculator: " + calculatedValues + System.lineSeparator()
						+ "    view:       " + viewedValues);
			}
		}

		assertTrue(differences.isEmpty(), () -> "the view and the calculator disagree on "
				+ differences.size() + " row(s):" + System.lineSeparator()
				+ String.join(System.lineSeparator(), differences));
		assertEquals(expectedByKey.size(), actualByKey.size());
	}

	private Map<String, AncillaryBucket> indexByKey(List<AncillaryBucket> buckets) {
		Map<String, AncillaryBucket> byKey = new LinkedHashMap<>();
		for (AncillaryBucket bucket : buckets) {
			byKey.put(String.join("|", bucket.route(), String.valueOf(bucket.dtd()),
					bucket.bucketDate().toString(), bucket.productType().name(),
					bucket.salesChannel().name()), bucket);
		}
		return byKey;
	}

	private String values(AncillaryBucket bucket) {
		return "band=" + bucket.dtdBand().label()
				+ " searches=" + bucket.searches()
				+ " bookings=" + bucket.bookings()
				+ " attached=" + bucket.attachedBookings()
				+ " units=" + bucket.attachedUnits()
				+ " adds=" + bucket.basketAdds()
				+ " removes=" + bucket.basketRemoves()
				+ " avgPrice=" + (bucket.avgPrice() == null ? "-" : bucket.avgPrice().stripTrailingZeros().toPlainString())
				+ " currency=" + (bucket.currency() == null ? "-" : bucket.currency());
	}

	private boolean insertDuplicateFails(JourneyEvent event) {
		try {
			eventHistoryRepository.append(event);
			return false;
		}
		catch (RuntimeException ex) {
			return true;
		}
	}

	// --- event helpers ------------------------------------------------------------------------

	private AttachRateQuery wideOpenQuery() {
		return new AttachRateQuery(List.of(), List.of(), List.of(),
				LocalDate.of(2026, 1, 1), LocalDate.of(2027, 1, 1), AttachRateGrouping.DTD, 0);
	}

	private Instant at(String isoInstant) {
		return Instant.parse(isoInstant);
	}

	private ChannelContext web() {
		return new ChannelContext(SalesChannel.WEB);
	}

	private ChannelContext mobile() {
		return new ChannelContext(SalesChannel.MOBILE);
	}

	private ProductContext product(String productId, ProductType type, String price) {
		return new ProductContext(productId, type, type.name(), new BigDecimal(price), "EUR");
	}

	private JourneyEvent search(String journeyId, String passengerId, FlightContext flight,
			ChannelContext channel, String isoInstant) {
		return new FlightSearched(journeyId, passengerId, flight, channel, at(isoInstant),
				"evt-" + journeyId + "-s-" + isoInstant, 1);
	}

	private JourneyEvent booking(String journeyId, String passengerId, FlightContext flight,
			ChannelContext channel, String isoInstant) {
		return new BookingCreated(journeyId, passengerId, "BKG-" + journeyId, flight, channel,
				at(isoInstant), "evt-" + journeyId + "-b-" + isoInstant, 1);
	}

	private JourneyEvent add(String journeyId, String passengerId, FlightContext flight,
			ChannelContext channel, String productId, ProductType type, String price, String isoInstant) {
		return new ProductAddedToBasket(journeyId, passengerId, product(productId, type, price), flight,
				channel, at(isoInstant), "evt-" + journeyId + "-a-" + productId + "-" + isoInstant, 1);
	}

	private JourneyEvent remove(String journeyId, String passengerId, FlightContext flight,
			ChannelContext channel, String productId, ProductType type, String price, String isoInstant) {
		return new ProductRemovedFromBasket(journeyId, passengerId, product(productId, type, price), flight,
				channel, at(isoInstant), "evt-" + journeyId + "-r-" + productId + "-" + isoInstant, 1);
	}
}
