package com.journey.ancillary.infrastructure;

import java.util.EnumMap;
import java.util.Map;

import com.journey.airlinejourney.domain.journeyevent.ProductType;
import com.journey.ancillary.domain.AncillaryOutcome;
import com.journey.ancillary.domain.JourneyProductOutcomeRepository;

import org.springframework.jdbc.core.JdbcTemplate;

/** Reads one journey's row set out of {@code journey_product_outcome}. */
public class JdbcJourneyProductOutcomeRepository implements JourneyProductOutcomeRepository {

	private static final String SQL =
			"SELECT product_type, outcome FROM journey_product_outcome WHERE journey_id = ?";

	private final JdbcTemplate jdbcTemplate;

	public JdbcJourneyProductOutcomeRepository(JdbcTemplate jdbcTemplate) {
		this.jdbcTemplate = jdbcTemplate;
	}

	@Override
	public Map<ProductType, AncillaryOutcome> findByJourneyId(String journeyId) {
		if (journeyId == null || journeyId.isBlank()) {
			return Map.of();
		}
		Map<ProductType, AncillaryOutcome> outcomes = new EnumMap<>(ProductType.class);
		jdbcTemplate.query(SQL, rs -> {
			outcomes.put(ProductType.valueOf(rs.getString("product_type")),
					AncillaryOutcome.valueOf(rs.getString("outcome")));
		}, journeyId);
		return outcomes;
	}
}
