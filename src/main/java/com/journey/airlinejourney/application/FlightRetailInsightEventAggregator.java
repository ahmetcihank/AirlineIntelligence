package com.journey.airlinejourney.application;

import java.util.List;
import java.util.Optional;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsight;
import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsightDerivationService;
import com.journey.airlinejourney.domain.flightinsight.FlightRetailInsightRepository;
import com.journey.airlinejourney.domain.insight.JourneyInsight;
import com.journey.airlinejourney.domain.insight.JourneyInsightRepository;
import com.journey.airlinejourney.domain.insight.JourneyInsightType;
import com.journey.airlinejourney.domain.journey.JourneyInsightsGeneratedEvent;
import com.journey.airlinejourney.domain.journeyevent.FlightContext;

import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class FlightRetailInsightEventAggregator {

	private final JourneyInsightRepository journeyInsightRepository;
	private final FlightRetailInsightRepository flightRetailInsightRepository;
	private final FlightRetailInsightDerivationService derivationService;

	public FlightRetailInsightEventAggregator(JourneyInsightRepository journeyInsightRepository,
			FlightRetailInsightRepository flightRetailInsightRepository,
			FlightRetailInsightDerivationService derivationService) {
		this.journeyInsightRepository = journeyInsightRepository;
		this.flightRetailInsightRepository = flightRetailInsightRepository;
		this.derivationService = derivationService;
	}

	// Runs after the journey-processing transaction commits (postgres) or after the resourceless
	// transaction the in-memory profile provides commits — both drive AFTER_COMMIT synchronization,
	// so a single profile-agnostic listener works for both. It executes on an async thread with no
	// ambient transaction; the repository calls it makes are each individually transactional.
	@Async
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void on(JourneyInsightsGeneratedEvent event) {
		if (event.newInsights().isEmpty()) {
			return;
		}

		FlightContext flightContext = event.flightContext();
		if (flightContext == null) {
			return;
		}

		boolean hasPaymentFriction = event.newInsights().stream()
				.anyMatch(insight -> insight.type() == JourneyInsightType.PAYMENT_FRICTION);

		if (!hasPaymentFriction) {
			return;
		}

		List<JourneyInsight> allInsightsForFlight = journeyInsightRepository.findByFlightKey(flightContext.flightKey());

		Optional<FlightRetailInsight> derived = derivationService.derive(flightContext, allInsightsForFlight);

		derived.ifPresent(flightRetailInsightRepository::save);
	}
}
