package com.journey.airlinejourney.infrastructure.demo;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;

import com.journey.airlinejourney.application.JourneyEventProcessingService;
import com.journey.airlinejourney.domain.journeyevent.AncillaryOfferShown;
import com.journey.airlinejourney.domain.journeyevent.BookingCreated;
import com.journey.airlinejourney.domain.journeyevent.ChannelContext;
import com.journey.airlinejourney.domain.journeyevent.CheckoutAbandoned;
import com.journey.airlinejourney.domain.journeyevent.FlightContext;
import com.journey.airlinejourney.domain.journeyevent.FlightSearched;
import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;
import com.journey.airlinejourney.domain.journeyevent.OfferContext;
import com.journey.airlinejourney.domain.journeyevent.OfferPlacement;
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
 * suggested actions, flight-level insights and ancillary outcomes are all derived downstream,
 * never written here.
 *
 * <p>That restraint is what makes the demo a test rather than a mock-up. The generator decides
 * which events a passenger produced; whether that adds up to "saw it and declined" or "never saw
 * it" is the classifier's answer, and if the classifier is wrong the demo visibly breaks.
 *
 * <p>Journeys are spread across the weeks before departure, and each one draws a fare, a channel
 * and — for the ones that book on a basic fare — a bag story from its band's configured mix.
 * Generation is fully deterministic for a given ({@code scenario}, {@code seed}) pair; all time
 * values derive from the flight's departure date, never from {@code Instant.now()}.
 */
@Component
@Profile("demo")
public class DemoDataGenerator {

	private static final Logger log = LoggerFactory.getLogger(DemoDataGenerator.class);

	// Cumulative second offsets of successive events within a journey, relative to its own start.
	// The longest story (bag added, payment fails, bag dropped, booking) uses eight.
	private static final int[] EVENT_OFFSETS_SECONDS = {0, 15, 40, 70, 110, 140, 185, 240, 290, 330};

	private static final int SECONDS_PER_DAY = 86_400;

	/**
	 * Head-room at the end of the day so every event of a journey lands on the day the journey was
	 * placed on. Without it a journey starting near midnight would spill into the next UTC day and
	 * be bucketed one day closer to departure than it was drawn at.
	 */
	private static final int JOURNEY_SPAN_HEADROOM_SECONDS = 600;

	// WEB 55% / MOBILE 40% / CALL_CENTER 5%, as cumulative thresholds over a 0-99 roll.
	private static final int WEB_THRESHOLD = 55;
	private static final int MOBILE_THRESHOLD = 95;

	private final JourneyEventProcessingService processingService;
	private final DemoProperties properties;

	public DemoDataGenerator(JourneyEventProcessingService processingService, DemoProperties properties) {
		this.processingService = processingService;
		this.properties = properties;
	}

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
	 * Builds the deterministic list of journeys and their events without any side effects. This is
	 * the observable output of the generator — safe to assert against in tests.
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
			plans.add(new JourneyPlan(i + 1, ordered.get(i), daysToDeparture,
					journeyStart(scenario, daysToDeparture, random), drawSalesChannel(random),
					DemoFareFamily.of(random.nextInt(100))));
		}

		Map<Integer, DemoBagOutcome> bagOutcomes = planBagOutcomes(scenario, plans);

		List<DemoJourney> journeys = new ArrayList<>(plans.size());
		for (JourneyPlan plan : plans) {
			journeys.add(buildJourney(scenario, plan, bagOutcomes.get(plan.index())));
		}
		return journeys;
	}

	/**
	 * Decides what each booking does about its bag by filling a per-band quota rather than tossing
	 * a coin per journey.
	 *
	 * <p>A per-journey draw is more lifelike but, at the twenty-odd bookings a band holds here, its
	 * sampling noise is larger than the effects the dataset exists to show: a healthy control
	 * flight can land at 17% in the very band where the leaking flight is supposed to be the
	 * anomaly, and the demo then argues against itself.
	 *
	 * <p>Only basic fares take part. A fare that already includes the bag is not a passenger who
	 * declined one, and mixing the two would make the quota describe something other than choice.
	 */
	private Map<Integer, DemoBagOutcome> planBagOutcomes(DemoScenario scenario, List<JourneyPlan> plans) {
		Map<DemoDtdBand, List<JourneyPlan>> eligibleByBand = new EnumMap<>(DemoDtdBand.class);
		for (JourneyPlan plan : plans) {
			if (plan.template() == JourneyTemplate.SUCCESSFUL && !plan.fareFamily().includesBag()) {
				eligibleByBand.computeIfAbsent(DemoDtdBand.of(plan.daysToDeparture()),
						band -> new ArrayList<>()).add(plan);
			}
		}

		Map<Integer, DemoBagOutcome> assigned = new LinkedHashMap<>();
		eligibleByBand.forEach((band, bookings) -> {
			// "Never shown" goes to mobile journeys first. The quota guarantees the headline; the
			// bias means the channel cut underneath it points at a real culprit rather than noise.
			List<JourneyPlan> ordering = new ArrayList<>(bookings);
			ordering.sort(Comparator.comparing((JourneyPlan plan) ->
					plan.salesChannel() == SalesChannel.MOBILE ? 0 : 1).thenComparing(JourneyPlan::index));

			List<JourneyPlan> remaining = new ArrayList<>(ordering);
			Map<DemoBagOutcome, Double> shares = scenario.ancillaryProfile().outcomeMix(band).shares();

			// NOT_SHOWN first so it draws from the mobile-heavy front of the ordering.
			assign(remaining, assigned, DemoBagOutcome.NOT_SHOWN,
					quota(shares.get(DemoBagOutcome.NOT_SHOWN), bookings.size()));
			for (Map.Entry<DemoBagOutcome, Double> entry : shares.entrySet()) {
				if (entry.getKey() == DemoBagOutcome.NOT_SHOWN) {
					continue;
				}
				assign(remaining, assigned, entry.getKey(), quota(entry.getValue(), bookings.size()));
			}
			// Rounding can leave a journey over; it behaves like the band's commonest story.
			remaining.forEach(plan -> assigned.put(plan.index(), DemoBagOutcome.SHOWN_NOT_ADDED));
		});
		return assigned;
	}

	private long quota(Double share, int total) {
		return share == null ? 0 : Math.round(share * total);
	}

	private void assign(List<JourneyPlan> remaining, Map<Integer, DemoBagOutcome> assigned,
			DemoBagOutcome outcome, long count) {
		for (long i = 0; i < count && !remaining.isEmpty(); i++) {
			assigned.put(remaining.remove(0).index(), outcome);
		}
	}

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

	private DemoJourney buildJourney(DemoScenario scenario, JourneyPlan plan, DemoBagOutcome bagOutcome) {
		String flightNumber = scenario.flightNumber();
		String passengerId = "pax-" + flightNumber + "-" + pad3(plan.index());
		String journeyId = "journey-" + flightNumber + "-" + pad3(plan.index());

		// Before offer tracking began, no ANCILLARY_OFFER_SHOWN was produced at all. Simulating
		// that honestly is what makes the UNTRACKED bucket on screen mean something.
		boolean offerTracked = !plan.start().isBefore(properties.getAncillaryOfferTrackingSince());

		JourneyContext context = new JourneyContext(journeyId, passengerId, scenario.flightContext(),
				new ChannelContext(plan.salesChannel()), scenario.ancillaryProfile(), plan.fareFamily(),
				plan.daysToDeparture(), plan.start(), offerTracked, new EventIds(flightNumber, plan.index()));

		List<JourneyEvent> events = switch (plan.template()) {
			case SUCCESSFUL -> bookedJourney(context, bagOutcome);
			case PAYMENT_FRICTION -> paymentFrictionJourney(context);
			case BAGGAGE_ABANDONMENT -> abandonmentJourney(context, bagProduct(context));
			case SEAT_ABANDONMENT -> abandonmentJourney(context, seatProduct(context));
		};

		return new DemoJourney(journeyId, passengerId, plan.template(), events);
	}

	// --- Journey shapes ---------------------------------------------------------------------------

	/**
	 * The only shape that books, and so the only one with an ancillary outcome. What it does about
	 * the bag is the whole story the demo is built to tell.
	 */
	private List<JourneyEvent> bookedJourney(JourneyContext context, DemoBagOutcome bagOutcome) {
		List<JourneyEvent> events = new ArrayList<>(8);
		int position = 0;
		events.add(flightSearched(context, position++));
		events.add(offerViewed(context, position++));

		// A fare that already includes the bag is never offered one, and never adds one.
		if (context.fareFamily().includesBag()) {
			events.add(productAdded(context, position++, seatProduct(context)));
			events.add(bookingCreated(context, position));
			return List.copyOf(events);
		}

		if (context.offerTracked() && bagOutcome != DemoBagOutcome.NOT_SHOWN) {
			events.add(ancillaryOfferShown(context, position++));
		}
		events.add(productAdded(context, position++, seatProduct(context)));

		ProductContext bag = bagProduct(context);
		switch (bagOutcome) {
			case BOUGHT -> events.add(productAdded(context, position++, bag));
			case ADDED_REMOVED -> {
				events.add(productAdded(context, position++, bag));
				events.add(productRemoved(context, position++, bag));
			}
			case REMOVED_AFTER_PAY_FAIL -> {
				events.add(productAdded(context, position++, bag));
				events.add(paymentFailed(context, position++));
				events.add(productRemoved(context, position++, bag));
			}
			case SHOWN_NOT_ADDED, NOT_SHOWN -> {
				// Nothing further: the difference between these two is whether the offer event
				// above was emitted at all.
			}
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

	/** Added then removed, and never booked: basket activity that is not an ancillary outcome. */
	private List<JourneyEvent> abandonmentJourney(JourneyContext context, ProductContext product) {
		return List.of(
				flightSearched(context, 0),
				offerViewed(context, 1),
				productAdded(context, 2, product),
				productRemoved(context, 3, product),
				checkoutAbandoned(context, 4, "ANCILLARY_REMOVED"));
	}

	// --- Event factories --------------------------------------------------------------------------

	private JourneyEvent flightSearched(JourneyContext context, int position) {
		return new FlightSearched(context.journeyId(), context.passengerId(), context.flight(),
				context.channel(), context.at(position), context.eventIds().next(), 1);
	}

	private JourneyEvent offerViewed(JourneyContext context, int position) {
		return new OfferViewed(context.journeyId(), context.passengerId(), context.offerContext(),
				context.flight(), context.channel(), context.at(position), context.eventIds().next(), 1);
	}

	private JourneyEvent ancillaryOfferShown(JourneyContext context, int position) {
		return new AncillaryOfferShown(context.journeyId(), context.passengerId(), bagProduct(context),
				OfferPlacement.CHECKOUT, context.flight(), context.channel(), context.at(position),
				context.eventIds().next(), 1);
	}

	private JourneyEvent productAdded(JourneyContext context, int position, ProductContext product) {
		return new ProductAddedToBasket(context.journeyId(), context.passengerId(), product, context.flight(),
				context.channel(), context.at(position), context.eventIds().next(), 1);
	}

	private JourneyEvent productRemoved(JourneyContext context, int position, ProductContext product) {
		return new ProductRemovedFromBasket(context.journeyId(), context.passengerId(), product,
				context.flight(), context.channel(), context.at(position), context.eventIds().next(), 1);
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
				"BKG-" + context.eventIds().scope(), context.offerContext(), context.flight(),
				context.channel(), context.at(position), context.eventIds().next(), 1);
	}

	// --- Products ---------------------------------------------------------------------------------

	private ProductContext bagProduct(JourneyContext context) {
		return new ProductContext("bag-" + context.eventIds().scope(), ProductType.BAG, "Checked bag 23kg",
				context.profile().bagPrice(), "EUR");
	}

	private ProductContext seatProduct(JourneyContext context) {
		return new ProductContext("seat-" + context.eventIds().scope(), ProductType.SEAT,
				"Extra legroom seat", context.profile().seatPrice(context.daysToDeparture()), "EUR");
	}

	// --- Helpers ----------------------------------------------------------------------------------

	private static String pad3(int value) {
		return String.format("%03d", value);
	}

	private static String pad2(int value) {
		return String.format("%02d", value);
	}

	/** A journey's placement and character, decided before any event is built. */
	private record JourneyPlan(int index, JourneyTemplate template, int daysToDeparture, Instant start,
			SalesChannel salesChannel, DemoFareFamily fareFamily) {
	}

	private record JourneyContext(
			String journeyId,
			String passengerId,
			FlightContext flight,
			ChannelContext channel,
			AncillaryProfile profile,
			DemoFareFamily fareFamily,
			int daysToDeparture,
			Instant start,
			boolean offerTracked,
			EventIds eventIds) {

		Instant at(int position) {
			return start.plusSeconds(EVENT_OFFSETS_SECONDS[position]);
		}

		/** Carries the fare family, which is what decides whether the bag was ever on sale. */
		OfferContext offerContext() {
			return new OfferContext("offer-" + eventIds.scope(), Optional.of(fareFamily.name()),
					Optional.of(fareFamily == DemoFareFamily.BUSINESS ? "BUSINESS" : "ECONOMY"),
					new BigDecimal("199.99"), "EUR");
		}
	}

	/**
	 * Hands out {@code evt-TK1001-001-01}, {@code -02}, … in emission order. A running counter,
	 * because the number of events in a journey now varies with its bag story.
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
