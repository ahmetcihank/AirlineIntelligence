package com.journey.ancillary.infrastructure;

import java.util.LinkedHashMap;
import java.util.Map;

import com.journey.airlinejourney.spi.JourneyAncillaryOutcomeView;
import com.journey.ancillary.domain.JourneyProductOutcomeRepository;

import org.springframework.stereotype.Component;

/**
 * Answers the journey module's SPI with this module's outcome classification.
 *
 * <p>Names rather than enums cross the boundary; see the SPI package for why.
 */
@Component
public class AncillaryOutcomeViewAdapter implements JourneyAncillaryOutcomeView {

	private final JourneyProductOutcomeRepository outcomeRepository;

	public AncillaryOutcomeViewAdapter(JourneyProductOutcomeRepository outcomeRepository) {
		this.outcomeRepository = outcomeRepository;
	}

	@Override
	public Map<String, String> outcomesFor(String journeyId) {
		Map<String, String> outcomes = new LinkedHashMap<>();
		outcomeRepository.findByJourneyId(journeyId)
				.forEach((productType, outcome) -> outcomes.put(productType.name(), outcome.name()));
		return outcomes;
	}
}
