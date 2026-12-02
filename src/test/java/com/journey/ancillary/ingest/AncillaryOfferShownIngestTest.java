package com.journey.ancillary.ingest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import com.journey.airlinejourney.application.JourneyEventProcessingService;
import com.journey.airlinejourney.application.PassengerJourneyStateProjectionService;
import com.journey.airlinejourney.domain.action.SuggestedActionDerivationService;
import com.journey.airlinejourney.domain.insight.JourneyInsightDerivationService;
import com.journey.airlinejourney.domain.journey.Journey;
import com.journey.airlinejourney.domain.journey.JourneyStage;
import com.journey.airlinejourney.domain.journeyevent.AncillaryOfferShown;
import com.journey.airlinejourney.domain.journeyevent.ChannelContext;
import com.journey.airlinejourney.domain.journeyevent.FlightContext;
import com.journey.airlinejourney.domain.journeyevent.FlightSearched;
import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventType;
import com.journey.airlinejourney.domain.journeyevent.OfferPlacement;
import com.journey.airlinejourney.domain.journeyevent.ProductContext;
import com.journey.airlinejourney.domain.journeyevent.ProductType;
import com.journey.airlinejourney.domain.journeyevent.SalesChannel;
import com.journey.airlinejourney.domain.journeystate.BasketStatus;
import com.journey.airlinejourney.infrastructure.api.JourneyEventRequest;
import com.journey.airlinejourney.infrastructure.persistence.InMemoryJourneyEventHistoryRepository;
import com.journey.airlinejourney.infrastructure.persistence.InMemoryJourneyInsightRepository;
import com.journey.airlinejourney.infrastructure.persistence.InMemoryJourneyRepository;
import com.journey.airlinejourney.infrastructure.persistence.InMemoryJourneySignalRepository;
import com.journey.airlinejourney.infrastructure.persistence.InMemoryPassengerJourneyStateRepository;
import com.journey.airlinejourney.infrastructure.persistence.InMemoryProcessedJourneyEventRepository;
import com.journey.airlinejourney.infrastructure.persistence.InMemorySuggestedActionRepository;
import com.journey.airlinejourney.domain.signal.JourneySignalDerivationService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * The first event the ancillary work adds to ingest.
 *
 * <p>It has to be inert. Displaying a card is not progress through a funnel, and if it moved a
 * journey's stage or raised a signal then simply rendering an offer would start changing what the
 * engine believes about the passenger. These tests are the guard on that.
 */
class AncillaryOfferShownIngestTest {

	private static final FlightContext FLIGHT =
			new FlightContext("TK1001", "IST", "LHR", java.time.LocalDate.of(2026, 8, 15));

	private InMemoryJourneyEventHistoryRepository historyRepository;
	private InMemoryJourneySignalRepository signalRepository;
	private InMemoryJourneyInsightRepository insightRepository;
	private InMemoryJourneyRepository journeyRepository;
	private JourneyEventProcessingService processingService;

	@BeforeEach
	void setUp() {
		historyRepository = new InMemoryJourneyEventHistoryRepository();
		signalRepository = new InMemoryJourneySignalRepository();
		insightRepository = new InMemoryJourneyInsightRepository();
		journeyRepository = new InMemoryJourneyRepository();
		InMemorySuggestedActionRepository actionRepository = new InMemorySuggestedActionRepository();

		processingService = new JourneyEventProcessingService(
				historyRepository,
				new InMemoryProcessedJourneyEventRepository(),
				journeyRepository,
				new PassengerJourneyStateProjectionService(new InMemoryPassengerJourneyStateRepository()),
				new JourneySignalDerivationService(),
				signalRepository,
				new JourneyInsightDerivationService(),
				insightRepository,
				new SuggestedActionDerivationService(actionRepository),
				event -> {
					// No listeners needed; the assertions read the repositories directly.
				});
	}

	@Test
	void theEventIsWrittenToHistory() {
		processingService.process(searched());
		processingService.process(offerShown());

		List<JourneyEvent> history = historyRepository.findRecentByJourney("P1", "J1", 10);

		assertEquals(List.of(JourneyEventType.FLIGHT_SEARCHED, JourneyEventType.ANCILLARY_OFFER_SHOWN),
				history.stream().map(JourneyEvent::type).toList());
	}

	@Test
	void showingAnOfferDoesNotMoveTheJourneyOn() {
		processingService.process(searched());
		processingService.process(offerShown());

		Journey journey = journeyRepository.findByJourneyId("J1").orElseThrow();

		assertEquals(JourneyStage.SEARCHING, journey.getCurrentStage(),
				"a rendered card is not intent and must not look like progress");
		assertEquals(BasketStatus.EMPTY, journey.getBasketStatus());
		assertEquals(JourneyEventType.ANCILLARY_OFFER_SHOWN, journey.getLastEventType());
	}

	@Test
	void showingAnOfferRaisesNoSignalAndNoInsight() {
		processingService.process(searched());
		processingService.process(offerShown());

		assertTrue(signalRepository.findByJourneyId("J1").isEmpty());
		assertTrue(insightRepository.findByJourneyId("J1").isEmpty());
	}

	@Test
	void theSameOfferShownTwiceIsHarmless() {
		// A page refresh re-renders the card; outcome classification asks only whether at least one
		// exists, so repeats must not accumulate into anything.
		processingService.process(searched());
		processingService.process(offerShown("evt-2"));
		processingService.process(offerShown("evt-3"));

		Journey journey = journeyRepository.findByJourneyId("J1").orElseThrow();
		assertEquals(JourneyStage.SEARCHING, journey.getCurrentStage());
		assertTrue(signalRepository.findByJourneyId("J1").isEmpty());
	}

	@Test
	void theHttpRequestMapsOntoTheEvent() {
		JourneyEventRequest request = new JourneyEventRequest();
		request.setEventId("evt-1");
		request.setJourneyId("J1");
		request.setPassengerId("P1");
		request.setEventType("ANCILLARY_OFFER_SHOWN");
		request.setOccurredAt(Instant.parse("2026-08-10T10:00:00Z"));
		request.setMetadata(Map.of("productType", "BAG", "productId", "bag-1",
				"price", "45.00", "currency", "EUR", "placement", "SEAT_MAP"));

		JourneyEvent event = request.toDomain();

		AncillaryOfferShown shown = assertAncillaryOfferShown(event);
		assertEquals(ProductType.BAG, shown.product().productType());
		assertEquals(OfferPlacement.SEAT_MAP, shown.placement());
	}

	@Test
	void anUnknownPlacementIsRecordedRatherThanRejected() {
		// A producer shipping a new placement must not start failing ingest for an optional detail.
		JourneyEventRequest request = new JourneyEventRequest();
		request.setEventId("evt-1");
		request.setJourneyId("J1");
		request.setPassengerId("P1");
		request.setEventType("ANCILLARY_OFFER_SHOWN");
		request.setOccurredAt(Instant.parse("2026-08-10T10:00:00Z"));
		request.setMetadata(Map.of("productType", "BAG", "placement", "SOMETHING_NEW"));

		assertEquals(OfferPlacement.UNKNOWN, assertAncillaryOfferShown(request.toDomain()).placement());
	}

	// --- Fixture ----------------------------------------------------------------------------------

	private AncillaryOfferShown assertAncillaryOfferShown(JourneyEvent event) {
		assertTrue(event instanceof AncillaryOfferShown, "expected an AncillaryOfferShown, got " + event);
		return (AncillaryOfferShown) event;
	}

	private JourneyEvent searched() {
		return new FlightSearched("J1", "P1", FLIGHT, web(), Instant.parse("2026-08-10T09:00:00Z"),
				"evt-1", 1);
	}

	private JourneyEvent offerShown() {
		return offerShown("evt-2");
	}

	private JourneyEvent offerShown(String eventId) {
		return new AncillaryOfferShown("J1", "P1",
				new ProductContext("bag-1", ProductType.BAG, "Checked bag 23kg",
						new java.math.BigDecimal("45.00"), "EUR"),
				OfferPlacement.CHECKOUT, FLIGHT, web(), Instant.parse("2026-08-10T09:05:00Z"),
				eventId, 1);
	}

	private ChannelContext web() {
		return new ChannelContext(SalesChannel.WEB);
	}
}
