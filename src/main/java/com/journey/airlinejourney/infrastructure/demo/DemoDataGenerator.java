package com.journey.airlinejourney.infrastructure.demo;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;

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
 * <p>Generation is fully deterministic for a given ({@code scenario}, {@code seed}) pair: passenger
 * / journey / event identifiers, the interleaving of journey shapes across the flight timeline and
 * every timestamp are reproducible across restarts. All time values are offsets from the scenario
 * {@code baseTime}, never {@code Instant.now()}.
 */
@Component
@Profile("demo")
public class DemoDataGenerator {

	private static final Logger log = LoggerFactory.getLogger(DemoDataGenerator.class);

	// Cumulative second offsets of successive events within a single journey, relative to the
	// journey's own start. The longest template (payment friction) uses all six; shorter templates
	// take the leading prefix. Chosen to read as a realistic, monotonically increasing timeline.
	private static final int[] EVENT_OFFSETS_SECONDS = {0, 15, 70, 140, 185, 240};

	// Journeys are spread across the flight timeline at this nominal spacing plus a small seeded
	// jitter, so a 120-journey flight spans ~60 minutes — within the 30–90 minute target window.
	private static final int JOURNEY_SPACING_SECONDS = 30;
	private static final int JOURNEY_JITTER_SECONDS = 20;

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

		List<DemoJourney> journeys = new ArrayList<>(ordered.size());
		for (int i = 0; i < ordered.size(); i++) {
			int index = i + 1; // 1-based, readable ids (pax-TK2002-001)
			Instant journeyStart = scenario.baseTime().plusSeconds(
					(long) i * JOURNEY_SPACING_SECONDS + random.nextInt(JOURNEY_JITTER_SECONDS));
			journeys.add(buildJourney(scenario, ordered.get(i), index, journeyStart, random));
		}
		return journeys;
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
		java.util.Collections.shuffle(templates, random);
		return templates;
	}

	private void addAll(List<JourneyTemplate> target, JourneyTemplate template, int count) {
		for (int i = 0; i < count; i++) {
			target.add(template);
		}
	}

	private DemoJourney buildJourney(DemoScenario scenario, JourneyTemplate template, int index,
			Instant journeyStart, Random random) {
		String flightNumber = scenario.flightNumber();
		String passengerId = "pax-" + flightNumber + "-" + pad3(index);
		String journeyId = "journey-" + flightNumber + "-" + pad3(index);
		FlightContext flight = scenario.flightContext();
		ChannelContext channel = new ChannelContext(index % 2 == 0 ? SalesChannel.MOBILE : SalesChannel.WEB);

		List<JourneyEvent> events = switch (template) {
			case SUCCESSFUL -> successfulJourney(journeyId, passengerId, flight, channel, index, journeyStart);
			case PAYMENT_FRICTION -> paymentFrictionJourney(journeyId, passengerId, flight, channel, index, journeyStart);
			case BAGGAGE_ABANDONMENT -> abandonmentJourney(journeyId, passengerId, flight, channel, index,
					journeyStart, ProductType.BAG, "Checked bag 23kg", "35.00");
			case SEAT_ABANDONMENT -> abandonmentJourney(journeyId, passengerId, flight, channel, index,
					journeyStart, ProductType.SEAT, "Extra legroom seat", "22.00");
		};

		return new DemoJourney(journeyId, passengerId, template, events);
	}

	// --- Journey templates -------------------------------------------------------------------

	private List<JourneyEvent> successfulJourney(String journeyId, String passengerId, FlightContext flight,
			ChannelContext channel, int index, Instant start) {
		return List.of(
				flightSearched(journeyId, passengerId, flight, channel, index, at(start, 0)),
				offerViewed(journeyId, passengerId, flight, channel, index, at(start, 1)),
				productAdded(journeyId, passengerId, flight, channel, index, at(start, 2),
						product(flight, index, ProductType.SEAT, "Standard seat", "12.00")),
				bookingCreated(journeyId, passengerId, flight, channel, index, at(start, 3)));
	}

	private List<JourneyEvent> paymentFrictionJourney(String journeyId, String passengerId, FlightContext flight,
			ChannelContext channel, int index, Instant start) {
		return List.of(
				flightSearched(journeyId, passengerId, flight, channel, index, at(start, 0)),
				offerViewed(journeyId, passengerId, flight, channel, index, at(start, 1)),
				productAdded(journeyId, passengerId, flight, channel, index, at(start, 2),
						product(flight, index, ProductType.SEAT, "Extra legroom seat", "22.00")),
				paymentFailed(journeyId, passengerId, flight, channel, index, 1, at(start, 3)),
				paymentFailed(journeyId, passengerId, flight, channel, index, 2, at(start, 4)),
				checkoutAbandoned(journeyId, passengerId, flight, channel, index, at(start, 5), "PAYMENT_FAILURE"));
	}

	private List<JourneyEvent> abandonmentJourney(String journeyId, String passengerId, FlightContext flight,
			ChannelContext channel, int index, Instant start, ProductType type, String name, String price) {
		ProductContext productContext = product(flight, index, type, name, price);
		return List.of(
				flightSearched(journeyId, passengerId, flight, channel, index, at(start, 0)),
				offerViewed(journeyId, passengerId, flight, channel, index, at(start, 1)),
				productAdded(journeyId, passengerId, flight, channel, index, at(start, 2), productContext),
				productRemoved(journeyId, passengerId, flight, channel, index, at(start, 3), productContext),
				checkoutAbandoned(journeyId, passengerId, flight, channel, index, at(start, 4), "ANCILLARY_REMOVED"));
	}

	// --- Event factories (all use canonical constructors so full flight context is carried) ----

	private JourneyEvent flightSearched(String journeyId, String passengerId, FlightContext flight,
			ChannelContext channel, int index, Instant occurredAt) {
		return new FlightSearched(journeyId, passengerId, flight, channel, occurredAt,
				eventId(flight, index, 1), 1);
	}

	private JourneyEvent offerViewed(String journeyId, String passengerId, FlightContext flight,
			ChannelContext channel, int index, Instant occurredAt) {
		OfferContext offer = new OfferContext("offer-" + flight.flightNumber() + "-" + pad3(index),
				Optional.of("ECONOMY_FLEX"), Optional.of("ECONOMY"), new BigDecimal("199.99"), "EUR");
		return new OfferViewed(journeyId, passengerId, offer, flight, channel, occurredAt,
				eventId(flight, index, 2), 1);
	}

	private JourneyEvent productAdded(String journeyId, String passengerId, FlightContext flight,
			ChannelContext channel, int index, Instant occurredAt, ProductContext product) {
		return new ProductAddedToBasket(journeyId, passengerId, product, flight, channel, occurredAt,
				eventId(flight, index, 3), 1);
	}

	private JourneyEvent productRemoved(String journeyId, String passengerId, FlightContext flight,
			ChannelContext channel, int index, Instant occurredAt, ProductContext product) {
		return new ProductRemovedFromBasket(journeyId, passengerId, product, flight, channel, occurredAt,
				eventId(flight, index, 4), 1);
	}

	private JourneyEvent paymentFailed(String journeyId, String passengerId, FlightContext flight,
			ChannelContext channel, int index, int attempt, Instant occurredAt) {
		return new PaymentFailed(journeyId, passengerId, "CARD_DECLINED", flight, channel, occurredAt,
				eventId(flight, index, 3 + attempt), 1);
	}

	private JourneyEvent checkoutAbandoned(String journeyId, String passengerId, FlightContext flight,
			ChannelContext channel, int index, Instant occurredAt, String reason) {
		return new CheckoutAbandoned(journeyId, passengerId, reason, flight, channel, occurredAt,
				eventId(flight, index, 6), 1);
	}

	private JourneyEvent bookingCreated(String journeyId, String passengerId, FlightContext flight,
			ChannelContext channel, int index, Instant occurredAt) {
		return new BookingCreated(journeyId, passengerId, "BKG-" + flight.flightNumber() + "-" + pad3(index),
				flight, channel, occurredAt, eventId(flight, index, 4), 1);
	}

	// --- Helpers -----------------------------------------------------------------------------

	private ProductContext product(FlightContext flight, int index, ProductType type, String name, String price) {
		return new ProductContext(
				type.name().toLowerCase() + "-" + flight.flightNumber() + "-" + pad3(index),
				type, name, new BigDecimal(price), "EUR");
	}

	private Instant at(Instant journeyStart, int eventPosition) {
		return journeyStart.plusSeconds(EVENT_OFFSETS_SECONDS[eventPosition]);
	}

	private String eventId(FlightContext flight, int journeyIndex, int eventSequence) {
		return "evt-" + flight.flightNumber() + "-" + pad3(journeyIndex) + "-" + pad2(eventSequence);
	}

	private String pad3(int value) {
		return String.format("%03d", value);
	}

	private String pad2(int value) {
		return String.format("%02d", value);
	}
}
