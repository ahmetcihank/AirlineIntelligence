package com.journey.ancillary.infrastructure;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

import com.journey.airlinejourney.domain.journeyevent.ProductType;
import com.journey.ancillary.domain.AncillaryActionType;
import com.journey.ancillary.domain.AncillaryInsightType;
import com.journey.ancillary.domain.AncillaryOutcome;
import com.journey.ancillary.domain.DtdBand;
import com.journey.ancillary.domain.InsightConfidence;
import com.journey.ancillary.domain.RouteAncillaryInsight;
import com.journey.ancillary.domain.RouteAncillaryInsightRepository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/**
 * Stores route-level findings in {@code route_ancillary_insight}.
 *
 * <p>Replace, not merge, and inside one transaction: the table is a snapshot of the last refresh.
 * A cell that stopped leaking has to vanish, and a half-replaced table would show the old and the
 * new findings side by side.
 */
public class JdbcRouteAncillaryInsightRepository implements RouteAncillaryInsightRepository {

	private static final String INSERT_SQL = """
			INSERT INTO route_ancillary_insight (insight_id, route, dtd_band, product_type, insight_type,
			                                     leaked_amount, currency, dominant_outcome,
			                                     suggested_action, reason, confidence, computed_at)
			VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""";

	private static final String SELECT_TOP_SQL = """
			SELECT insight_id, route, dtd_band, product_type, insight_type, leaked_amount, currency,
			       dominant_outcome, suggested_action, reason, confidence, computed_at
			  FROM route_ancillary_insight
			 ORDER BY leaked_amount DESC
			 LIMIT ?""";

	private final JdbcTemplate jdbcTemplate;

	public JdbcRouteAncillaryInsightRepository(JdbcTemplate jdbcTemplate) {
		this.jdbcTemplate = jdbcTemplate;
	}

	@Override
	@Transactional
	public void replaceAll(List<RouteAncillaryInsight> insights) {
		jdbcTemplate.update("DELETE FROM route_ancillary_insight");
		for (RouteAncillaryInsight insight : insights) {
			jdbcTemplate.update(INSERT_SQL,
					insight.insightId(), insight.route(), insight.dtdBand().label(),
					insight.productType().name(), insight.insightType().name(),
					insight.leakedAmount(), insight.currency(), insight.dominantOutcome().name(),
					insight.suggestedAction().name(), insight.reason(), insight.confidence().name(),
					Timestamp.from(insight.computedAt()));
		}
	}

	@Override
	public List<RouteAncillaryInsight> findTop(int limit) {
		if (limit <= 0) {
			return List.of();
		}
		return jdbcTemplate.query(SELECT_TOP_SQL, (rs, rowNum) -> new RouteAncillaryInsight(
				rs.getString("insight_id"),
				rs.getString("route"),
				DtdBand.fromLabel(rs.getString("dtd_band")),
				ProductType.valueOf(rs.getString("product_type")),
				AncillaryInsightType.valueOf(rs.getString("insight_type")),
				rs.getBigDecimal("leaked_amount"),
				rs.getString("currency"),
				AncillaryOutcome.valueOf(rs.getString("dominant_outcome")),
				AncillaryActionType.valueOf(rs.getString("suggested_action")),
				rs.getString("reason"),
				InsightConfidence.valueOf(rs.getString("confidence")),
				toInstant(rs.getTimestamp("computed_at"))), limit);
	}

	@Override
	public long count() {
		Long rows = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM route_ancillary_insight", Long.class);
		return rows == null ? 0L : rows;
	}

	private Instant toInstant(Timestamp timestamp) {
		return timestamp == null ? null : timestamp.toInstant();
	}
}
