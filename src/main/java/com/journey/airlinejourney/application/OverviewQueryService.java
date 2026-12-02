package com.journey.airlinejourney.application;

import java.util.List;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsight;
import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsightRepository;
import com.journey.airlinejourney.domain.journey.JourneyRepository;
import com.journey.airlinejourney.domain.journeyevent.JourneyEvent;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventHistoryRepository;
import com.journey.airlinejourney.domain.journeyevent.JourneyEventType;
import com.journey.airlinejourney.domain.signal.JourneySignalRepository;
import com.journey.airlinejourney.domain.signal.JourneySignalType;
import com.journey.airlinejourney.spi.AncillarySummaryProvider;

/**
 * Read-only query use case for the Overview page. It only reads already-persisted projections
 * (counts and recent records) through the repositories that own each piece of data; it performs no
 * signal/insight/risk derivation, publishes no events and has no side effects.
 */
@Service
public class OverviewQueryService {

	static final int RECENT_FLIGHT_RISK_LIMIT = 5;
	static final int RECENT_JOURNEY_ACTIVITY_LIMIT = 6;

	private final JourneyRepository journeyRepository;
	private final JourneySignalRepository signalRepository;
	private final JourneyEventHistoryRepository eventHistoryRepository;
	private final FlightRetailInsightRepository flightRetailInsightRepository;
	// Optional on purpose: the journey engine is complete without a downstream read model, and
	// must keep answering if none is registered.
	private final ObjectProvider<AncillarySummaryProvider> ancillarySummaryProvider;

	public OverviewQueryService(JourneyRepository journeyRepository, JourneySignalRepository signalRepository,
			JourneyEventHistoryRepository eventHistoryRepository,
			FlightRetailInsightRepository flightRetailInsightRepository,
			ObjectProvider<AncillarySummaryProvider> ancillarySummaryProvider) {
		this.journeyRepository = journeyRepository;
		this.signalRepository = signalRepository;
		this.eventHistoryRepository = eventHistoryRepository;
		this.flightRetailInsightRepository = flightRetailInsightRepository;
		this.ancillarySummaryProvider = ancillarySummaryProvider;
	}

	@Transactional(readOnly = true)
	public OverviewSummary getOverview() {
		long activeJourneys = journeyRepository.count();
		long paymentFriction = signalRepository.countBySignalType(JourneySignalType.PAYMENT_FRICTION_DETECTED);
		long checkoutAbandonments = eventHistoryRepository.countByEventType(JourneyEventType.CHECKOUT_ABANDONED);
		long flightsAtRisk = flightRetailInsightRepository.countDistinctFlightKeys();

		List<FlightRetailInsight> recentFlightRisks = flightRetailInsightRepository.findRecent(RECENT_FLIGHT_RISK_LIMIT);
		List<JourneyEvent> recentJourneyActivity = eventHistoryRepository.findRecent(RECENT_JOURNEY_ACTIVITY_LIMIT);

		AncillarySummaryProvider provider = ancillarySummaryProvider.getIfAvailable();
		AncillarySummaryProvider.AncillarySummary ancillary = provider == null ? null : provider.summarise();

		return new OverviewSummary(activeJourneys, paymentFriction, checkoutAbandonments, flightsAtRisk,
				recentFlightRisks, recentJourneyActivity,
				ancillary == null ? AncillarySummaryProvider.AncillarySummary.empty() : ancillary);
	}
}
