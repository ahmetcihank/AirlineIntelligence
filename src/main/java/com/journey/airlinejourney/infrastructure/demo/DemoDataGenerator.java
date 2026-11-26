package com.journey.airlinejourney.infrastructure.demo;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;

import com.journey.airlinejourney.application.JourneyEventProcessingService;
import com.journey.airlinejourney.domain.journeyevent.BookingCreated;
import com.journey.airlinejourney.domain.journeyevent.ChannelContext;
import com.journey.airlinejourney.domain.journeyevent.CheckoutAbandoned;
import com.journey.airlinejourney.domain.journeyevent.FlightContext;
import com.journey.airlinejourney.domain.journeyevent.FlightSearched;
import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;
import com.journey.airlinejourney.domain.journeyevent.OfferContext;
import com.journey.airlinejourney.domain.journeyevent.OfferViewed;
import com.journey.airlinejourney.domain.journeyevent.PaymentFailed;
import com.journey.airlinejourney.domain.journeyevent.ProductAddedToBasket;
import com.journey.airlinejourney.domain.journeyevent.ProductContext;
import com.journey.airlinejourney.domain.journeyevent.ProductRemovedFromBasket;
import com.journey.airlinejourney.domain.journeyevent.ProductType;
import com.journey.airlinejourney.domain.journeyevent.SalesChannel;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Turns a {@link DemoScenario} into raw {@link JourneyEvent}s and feeds them through the real
 * {@link JourneyEventProcessingService}. It generates <em>facts only</em>: signals, insights,
 * suggested actions and flight-level insights are all derived by the production pipeline, never
 * created here.
 *
 * <p>Journeys are spread across the weeks before departure rather than bunched into one hour. Each
 * one draws a days-to-departure value from the {@link BookingCurve} and is placed on that day, so
 * the generated history has a real DTD axis — without it the ancillary attach-rate grid collapses
 * into a single column and shows nothing.
 *
 * <p>Generation is fully deterministic for a given ({@code scenario}, {@code seed}) pair: passenger
 * / journey / event identifiers, the interleaving of journey shapes, the drawn DTDs, sales channels
 * and every timestamp are reproducible across restarts. All time values derive from the flight's
 * departure date, never from {@code Instant.now()}.
 */
@Component
@Profile("demo")
public class DemoDataGenerator {

	private static final Logger log = LoggerFactory.getLogger(DemoDataGenerator.class);

	// Cumulative second offsets of successive events within a single journey, relative to the
	// journey's own start. The longest templates use all six; shorter ones take the leading prefix.
	// Chosen to read as a realistic, monotonically increasing timeline.
	private static final int[] EVENT_OFFSETS_SECONDS = {0, 15, 70, 140, 185, 240};

	private static final int SECONDS_PER_DAY = 86_400;

	/**
	 * Head-room reserved at the end of the day so every event of a journey falls on the day the
	 * journey was placed on. Without it a journey starting at 23:59 would spill into the next UTC
	 * day and be bucketed one DTD closer to departure than it was drawn at.
	 */
	private static final int JOURNEY_SPAN_HEADROOM_SECONDS = 300;

	// WEB 55% / MOBILE 40% / CALL_CENTER 5%, as cumulative thresholds over a 0-99 roll.
	private static final int WEB_THRESHOLD = 55;
	private static final int MOBILE_THRESHOLD = 95;

	private final JourneyEventProcessingService processingService;
	private final DemoProperties properties;

	public DemoDataGenerator(JourneyEventProcessingService processingService, DemoProperties properties) {
		this.processingService = processingService;
		this.properties = properties;
	}

	/**
	 * Generates the scenario's journeys and pushes every event through the processing pipeline.
	 *
	 * @return the number of passenger journeys generated
	 */
	public int generate(DemoScenario scenario) {
		List<DemoJourney> journeys = buildJourneys(scenario);
		for (DemoJourney journey : journeys) {
			for (JourneyEvent event : journey.events()) {
				log.debug("Processing demo event {} ({}) for journey {}",
						event.getEventId(), event.getType(), journey.journeyId());
				processingService.process(event);
			}
		}
		return journeys.size();
	}

	/**
	 * Builds the deterministic list of journeys and their events for a scenario without any side
	 * effects. This is the observable output of the generator — safe to assert against in tests.
	 */
	public List<DemoJourney> buildJourneys(DemoScenario scenario) {
		if (scenario == null) {
			throw new IllegalArgumentException("scenario cannot be null");
		}

		// A per-scenario seed keeps each flight independent yet reproducible for a given global seed.
		Random random = new Random(properties.getSeed() ^ scenario.flightNumber().hashCode());

		List<JourneyTemplate> ordered = interleavedTemplates(scenario, random);

		List<JourneyPlan> plans = new ArrayList<>(ordered.size());
		for (int i = 0; i < ordered.size(); i++) {
			int daysToDeparture = BookingCurve.drawDaysToDeparture(random);
			plans.add(new JourneyPlan(i + 1, // 1-based, readable ids (pax-TK2002-001)
					ordered.get(i), daysToDeparture, journeyStart(scenario, daysToDeparture, random),
					drawSalesChannel(random)));
		}

		Set<Integer> bagAttached = planBagAttachment(scenario, plans);

		List<DemoJourney> journeys = new ArrayList<>(plans.size());
		for (JourneyPlan plan : plans) {
			journeys.add(buildJourney(scenario, plan, bagAttached.contains(plan.index())));
		}
		return journeys;
	}

	/**
	 * Decides which bookings carry a bag by filling a per-band quota, not by tossing a coin per
	 * journey.
	 *
	 * <p>A per-journey draw is more lifelike but, at the twenty-odd bookings a band holds here, its
	 * sampling noise is larger than the effect the dataset exists to show: a healthy control flight
	 * can land at 17% in the very band where the leaking flight is supposed to be the anomaly, and
	 * the demo then argues against itself. Filling a quota makes each flight's configured profile
	 * the thing you actually see.
	 *
	 * <p>Which bookings get the bag is still arbitrary — the plans are in shuffled order, so taking
	 * the first of a band spreads attaches across channels and days without another random draw.
	 */
	private Set<Integer> planBagAttachment(DemoScenario scenario, List<JourneyPlan> plans) {
		Map<DemoDtdBand, List<JourneyPlan>> bookingsByBand = new EnumMap<>(DemoDtdBand.class);
		for (JourneyPlan plan : plans) {
			if (plan.template() == JourneyTemplate.SUCCESSFUL) {
				bookingsByBand.computeIfAbsent(DemoDtdBand.of(plan.daysToDeparture()), band -> new ArrayList<>())
						.add(plan);
			}
		}

		Set<Integer> attached = new LinkedHashSet<>();
		bookingsByBand.forEach((band, bookings) -> {
			long quota = Math.round(scenario.ancillaryProfile().bagAttachRate(band) * bookings.size());
			for (int i = 0; i < quota; i++) {
				attached.add(bookings.get(i).index());
			}
		});
		return attached;
	}

	/**
	 * Produces the full multiset of templates for the scenario and shuffles it with the seeded
	 * {@link Random} so journey shapes interleave realistically over the timeline while remaining
	 * reproducible.
	 */
	private List<JourneyTemplate> interleavedTemplates(DemoScenario scenario, Random random) {
		List<JourneyTemplate> templates = new ArrayList<>(scenario.totalJourneys());
		addAll(templates, JourneyTemplate.SUCCESSFUL, scenario.successfulJourneys());
		addAll(templates, JourneyTemplate.PAYMENT_FRICTION, scenario.paymentFrictionJourneys());
		addAll(templates, JourneyTemplate.BAGGAGE_ABANDONMENT, scenario.baggageAbandonmentJourneys());
		addAll(templates, JourneyTemplate.SEAT_ABANDONMENT, scenario.seatAbandonmentJourneys());
		Collections.shuffle(templates, random);
		return templates;
	}

	private void addAll(List<JourneyTemplate> target, JourneyTemplate template, int count) {
		for (int i = 0; i < count; i++) {
			target.add(template);
		}
	}

	/** The journey's start instant: a random time of day, on the day its drawn DTD puts it on. */
	private Instant journeyStart(DemoScenario scenario, int daysToDeparture, Random random) {
		LocalDate day = scenario.flightContext().departureDate().minusDays(daysToDeparture);
		int secondOfDay = random.nextInt(SECONDS_PER_DAY - JOURNEY_SPAN_HEADROOM_SECONDS);
		return day.atStartOfDay(ZoneOffset.UTC).toInstant().plusSeconds(secondOfDay);
	}

	private SalesChannel drawSalesChannel(Random random) {
		int roll = random.nextInt(100);
		if (roll < WEB_THRESHOLD) {
			return SalesChannel.WEB;
		}
		return roll < MOBILE_THRESHOLD ? SalesChannel.MOBILE : SalesChannel.CALL_CENTER;
	}

	private DemoJourney buildJourney(DemoScenario scenario, JourneyPlan plan, boolean bagAttached) {
		String flightNumber = scenario.flightNumber();
		String passengerId = "pax-" + flightNumber + "-" + pad3(plan.index());
		String journeyId = "journey-" + flightNumber + "-" + pad3(plan.index());
		FlightContext flight = scenario.flightContext();
		ChannelContext channel = new ChannelContext(plan.salesChannel());
		JourneyContext context = new JourneyContext(journeyId, passengerId, flight, channel,
				scenario.ancillaryProfile(), plan.daysToDeparture(), plan.start(),
				new EventIds(flightNumber, plan.index()));

		List<JourneyEvent> events = switch (plan.template()) {
			case SUCCESSFUL -> successfulJourney(context, bagAttached);
			case PAYMENT_FRICTION -> paymentFrictionJourney(context);
			case BAGGAGE_ABANDONMENT -> abandonmentJourney(context, bagProduct(context));
			case SEAT_ABANDONMENT -> abandonmentJourney(context, seatProduct(context));
		};

		return new DemoJourney(journeyId, passengerId, plan.template(), events);
	}

	// --- Journey templates -------------------------------------------------------------------

	/**
	 * The only template that books, and therefore the only one that can produce an attach. Whether
	 * the bag is in the basket at checkout is what the flight's {@link AncillaryProfile} decides.
	 */
	private List<JourneyEvent> successfulJourney(JourneyContext context, boolean bagAttached) {
		List<JourneyEvent> events = new ArrayList<>(5);
		int position = 0;
		events.add(flightSearched(context, position++));
		events.add(offerViewed(context, position++));
		events.add(productAdded(context, position++, seatProduct(context)));
		if (bagAttached) {
			events.add(productAdded(context, position++, bagProduct(context)));
		}
		events.add(bookingCreated(context, position));
		return List.copyOf(events);
	}

	private List<JourneyEvent> paymentFrictionJourney(JourneyContext context) {
		return List.of(
				flightSearched(context, 0),
				offerViewed(context, 1),
				productAdded(context, 2, seatProduct(context)),
				paymentFailed(context, 3),
				paymentFailed(context, 4),
				checkoutAbandoned(context, 5, "PAYMENT_FAILURE"));
	}

	/** Added then removed: basket activity that never becomes an attach. */
	private List<JourneyEvent> abandonmentJourney(JourneyContext context, ProductContext product) {
		return List.of(
				flightSearched(context, 0),
				offerViewed(context, 1),
				productAdded(context, 2, product),
				productRemoved(context, 3, product),
				checkoutAbandoned(context, 4, "ANCILLARY_REMOVED"));
	}

	// --- Event factories (all use canonical constructors so full flight context is carried) ----

	private JourneyEvent flightSearched(JourneyContext context, int position) {
		return new FlightSearched(context.journeyId(), context.passengerId(), context.flight(),
				context.channel(), context.at(position), context.eventIds().next(), 1);
	}

	private JourneyEvent offerViewed(JourneyContext context, int position) {
		OfferContext offer = new OfferContext("offer-" + context.eventIds().scope(),
				Optional.of("ECONOMY_FLEX"), Optional.of("ECONOMY"), new BigDecimal("199.99"), "EUR");
		return new OfferViewed(context.journeyId(), context.passengerId(), offer, context.flight(),
				context.channel(), context.at(position), context.eventIds().next(), 1);
	}

	private JourneyEvent productAdded(JourneyContext context, int position, ProductContext product) {
		return new ProductAddedToBasket(context.journeyId(), context.passengerId(), product, context.flight(),
				context.channel(), context.at(position), context.eventIds().next(), 1);
	}

	private JourneyEvent productRemoved(JourneyContext context, int position, ProductContext product) {
		return new ProductRemovedFromBasket(context.journeyId(), context.passengerId(), product, context.flight(),
				context.channel(), context.at(position), context.eventIds().next(), 1);
	}

	private JourneyEvent paymentFailed(JourneyContext context, int position) {
		return new PaymentFailed(context.journeyId(), context.passengerId(), "CARD_DECLINED", context.flight(),
				context.channel(), context.at(position), context.eventIds().next(), 1);
	}

	private JourneyEvent checkoutAbandoned(JourneyContext context, int position, String reason) {
		return new CheckoutAbandoned(context.journeyId(), context.passengerId(), reason, context.flight(),
				context.channel(), context.at(position), context.eventIds().next(), 1);
	}

	private JourneyEvent bookingCreated(JourneyContext context, int position) {
		return new BookingCreated(context.journeyId(), context.passengerId(),
				"BKG-" + context.eventIds().scope(), context.flight(), context.channel(),
				context.at(position), context.eventIds().next(), 1);
	}

	// --- Products ------------------------------------------------------------------------------

	private ProductContext bagProduct(JourneyContext context) {
		return new ProductContext("bag-" + context.eventIds().scope(), ProductType.BAG, "Checked bag 23kg",
				context.profile().bagPrice(), "EUR");
	}

	private ProductContext seatProduct(JourneyContext context) {
		return new ProductContext("seat-" + context.eventIds().scope(), ProductType.SEAT, "Extra legroom seat",
				context.profile().seatPrice(context.daysToDeparture()), "EUR");
	}

	// --- Helpers -----------------------------------------------------------------------------

	private static String pad3(int value) {
		return String.format("%03d", value);
	}

	private static String pad2(int value) {
		return String.format("%02d", value);
	}

	/** A journey's placement on the timeline, decided before any event is built. */
	private record JourneyPlan(int index, JourneyTemplate template, int daysToDeparture, Instant start,
			SalesChannel salesChannel) {
	}

	/** Everything the event factories need about the journey being built. */
	private record JourneyContext(
			String journeyId,
			String passengerId,
			FlightContext flight,
			ChannelContext channel,
			AncillaryProfile profile,
			int daysToDeparture,
			Instant start,
			EventIds eventIds) {

		Instant at(int position) {
			return start.plusSeconds(EVENT_OFFSETS_SECONDS[position]);
		}
	}

	/**
	 * Hands out {@code evt-TK1001-001-01}, {@code -02}, … in emission order. A running counter
	 * rather than a per-event-type number, because the number of events in a journey now varies
	 * with whether a bag was attached and fixed numbering would collide.
	 */
	private static final class EventIds {

		private final String scope;
		private int next = 1;

		EventIds(String flightNumber, int journeyIndex) {
			this.scope = flightNumber + "-" + pad3(journeyIndex);
		}

		String scope() {
			return scope;
		}

		String next() {
			return "evt-" + scope + "-" + pad2(next++);
		}
	}
}
