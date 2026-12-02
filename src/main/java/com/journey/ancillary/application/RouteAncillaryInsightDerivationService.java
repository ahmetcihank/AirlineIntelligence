package com.journey.ancillary.application;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.journey.ancillary.domain.AncillaryActionPolicy;
import com.journey.ancillary.domain.InsightConfidence;
import com.journey.ancillary.domain.LeakageCell;
import com.journey.ancillary.domain.RouteAncillaryInsight;
import com.journey.ancillary.domain.RouteAncillaryInsightRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Turns the current leakage picture into stored, route-level findings.
 *
 * <p>Runs at the end of every bucket refresh and replaces the table wholesale, because a finding
 * is a statement about how things are now. Keeping yesterday's alongside today's would quietly
 * turn a snapshot into a history nobody maintains — and a cell that has been fixed would go on
 * warning about itself.
 *
 * <p>Low-confidence findings are produced and stored. They are kept off the overview, not deleted:
 * a thin signal is still worth having when someone goes looking, it is just not worth putting in
 * front of someone who did not ask.
 */
@Service
public class RouteAncillaryInsightDerivationService {

	private static final Logger log = LoggerFactory.getLogger(RouteAncillaryInsightDerivationService.class);

	private final LeakageService leakageService;
	private final RouteAncillaryInsightRepository insightRepository;
	private final AncillaryActionPolicy actionPolicy;
	private final AncillaryProperties properties;
	private final Clock clock;

	public RouteAncillaryInsightDerivationService(LeakageService leakageService,
			RouteAncillaryInsightRepository insightRepository, AncillaryActionPolicy actionPolicy,
			AncillaryProperties properties, Clock clock) {
		this.leakageService = leakageService;
		this.insightRepository = insightRepository;
		this.actionPolicy = actionPolicy;
		this.properties = properties;
		this.clock = clock;
	}

	/** @return how many findings the table now holds */
	public int deriveAll() {
		Instant now = clock.instant();
		java.time.LocalDate today = java.time.LocalDate.ofInstant(now, java.time.ZoneOffset.UTC);

		LeakageReport report = leakageService.leakage(new LeakageQuery(List.of(), List.of(),
				today.minusDays(properties.getWindowDays()), today, Integer.MAX_VALUE,
				com.journey.ancillary.domain.AttachRateQuery.DEFAULT_MIN_BOOKINGS));

		List<RouteAncillaryInsight> insights = new ArrayList<>();
		for (LeakageCell cell : report.cells()) {
			actionPolicy.recommend(cell).ifPresent(recommendation -> insights.add(
					new RouteAncillaryInsight(
							RouteAncillaryInsight.idFor(cell.route(), cell.dtdBand(), cell.productType()),
							cell.route(), cell.dtdBand(), cell.productType(),
							recommendation.insightType(), cell.leakedAmount(), cell.currency(),
							cell.dominantOutcome(), recommendation.actionType(), recommendation.reason(),
							InsightConfidence.of(cell.eligibleBookings(), cell.peerCount()), now)));
		}

		insightRepository.replaceAll(insights);
		log.info("Derived {} route ancillary insights", insights.size());
		return insights.size();
	}
}
