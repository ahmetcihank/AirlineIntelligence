package com.journey.ancillary.infrastructure;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.journey.airlinejourney.spi.AncillarySummaryProvider;
import com.journey.ancillary.domain.RouteAncillaryInsight;
import com.journey.ancillary.domain.RouteAncillaryInsightRepository;

import org.springframework.stereotype.Component;

/**
 * The overview's ancillary headline, read from the stored findings rather than recomputed.
 *
 * <p>The overview is the page everyone opens first, so it must not trigger a full leakage pass; it
 * reads what the last refresh already decided.
 *
 * <p>Low-confidence findings are left out. On a page nobody asked a question to get to, a number
 * without its caveats attached is read as fact, and a gap drawn from twenty bookings against four
 * peers does not deserve that.
 */
@Component
public class AncillarySummaryAdapter implements AncillarySummaryProvider {

	/** The overview shows a headline, not a list; three is as many as earns the space. */
	static final int TOP_INSIGHTS = 3;

	/** Enough to total honestly without scanning a table nobody is paging through. */
	private static final int TOTALS_SCAN_LIMIT = 500;

	private final RouteAncillaryInsightRepository insightRepository;

	public AncillarySummaryAdapter(RouteAncillaryInsightRepository insightRepository) {
		this.insightRepository = insightRepository;
	}

	@Override
	public AncillarySummary summarise() {
		List<RouteAncillaryInsight> reportable = insightRepository.findTop(TOTALS_SCAN_LIMIT).stream()
				.filter(insight -> insight.confidence().isReportableOnOverview())
				.toList();

		Map<String, BigDecimal> leaked = new LinkedHashMap<>();
		for (RouteAncillaryInsight insight : reportable) {
			if (insight.currency() != null && insight.leakedAmount() != null) {
				leaked.merge(insight.currency(), insight.leakedAmount(), BigDecimal::add);
			}
		}

		List<TopInsight> top = new ArrayList<>();
		for (RouteAncillaryInsight insight : reportable.stream().limit(TOP_INSIGHTS).toList()) {
			top.add(new TopInsight(insight.route(), insight.dtdBand().label(),
					insight.productType().name(), insight.insightType().name(),
					insight.leakedAmount(), insight.currency(), insight.dominantOutcome().name(),
					insight.suggestedAction().name(), insight.reason(), insight.confidence().name()));
		}

		return new AncillarySummary(leaked, top);
	}
}
