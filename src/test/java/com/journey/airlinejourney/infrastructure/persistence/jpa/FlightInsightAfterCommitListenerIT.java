package com.journey.airlinejourney.infrastructure.persistence.jpa;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import com.journey.airlinejourney.application.JourneyEventProcessingService;
import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsight;
import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsightRepository;
import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsightType;
import com.journey.airlinejourney.domain.journeyevent.ChannelContext;
import com.journey.airlinejourney.domain.journeyevent.FlightContext;
import com.journey.airlinejourney.domain.journeyevent.PaymentFailed;
import com.journey.airlinejourney.domain.journeyevent.SalesChannel;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Verifies the restored {@code @Async @TransactionalEventListener(AFTER_COMMIT)} flow: flight-level
 * insight aggregation happens only after journey processing commits. This test is intentionally NOT
 * {@code @Transactional} — an AFTER_COMMIT listener never fires inside a rolled-back test
 * transaction — so it commits for real and awaits the asynchronous listener.
 */
class FlightInsightAfterCommitListenerIT extends AbstractPostgresIntegrationTest {

	@Autowired
	private JourneyEventProcessingService processingService;
	@Autowired
	private FlightRetailInsightRepository flightRetailInsightRepository;

	private static final LocalDate DEPARTURE = LocalDate.of(2026, 8, 1);
	private static final FlightContext FLIGHT = new FlightContext("PC-LISTEN", "SAW", "AMS", DEPARTURE);

	@Test
	void derivesFlightRetailInsightAfterEnoughJourneysCommit() {
		for (int i = 1; i <= 3; i++) {
			PaymentFailed event = new PaymentFailed("J-LISTEN-" + i, "P-LISTEN-" + i, "CARD_DECLINED",
					FLIGHT, new ChannelContext(SalesChannel.WEB),
					Instant.parse("2026-07-20T10:0" + i + ":00Z"), "EVT-LISTEN-" + i, 1);
			processingService.process(event);
		}

		String flightKey = FLIGHT.flightKey();
		await().atMost(Duration.ofSeconds(15)).untilAsserted(() ->
				assertFalse(flightRetailInsightRepository.findByFlightKey(flightKey).isEmpty(),
						"flight retail insight should be derived after commit"));

		List<FlightRetailInsight> insights = flightRetailInsightRepository.findByFlightKey(flightKey);
		assertEquals(1, insights.size());
		assertEquals(3, insights.get(0).getAffectedJourneyCount());
		assertEquals(FlightRetailInsightType.HIGH_PAYMENT_FRICTION_ON_FLIGHT, insights.get(0).getType());
	}
}
