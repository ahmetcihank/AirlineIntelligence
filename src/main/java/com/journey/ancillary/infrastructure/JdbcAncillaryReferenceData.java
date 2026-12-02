package com.journey.ancillary.infrastructure;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.journey.airlinejourney.domain.journeyevent.ProductType;
import com.journey.ancillary.domain.AncillaryTrackingConfig;
import com.journey.ancillary.domain.FareFamilyCatalog;
import com.journey.ancillary.domain.RouteMeta;
import com.journey.ancillary.domain.RouteMetaRepository;

import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Reference data from {@code fare_family_includes}, {@code route_meta} and {@code app_config}.
 *
 * <p>Read on demand rather than cached: these tables are tiny and change when a human changes
 * them, so a stale cache would be a far more likely source of a wrong answer than the query cost
 * it saves.
 */
public class JdbcAncillaryReferenceData
		implements FareFamilyCatalog, RouteMetaRepository, AncillaryTrackingConfig {

	private final JdbcTemplate jdbcTemplate;

	public JdbcAncillaryReferenceData(JdbcTemplate jdbcTemplate) {
		this.jdbcTemplate = jdbcTemplate;
	}

	@Override
	public boolean includes(String fareFamily, ProductType productType) {
		if (fareFamily == null || productType == null) {
			return false;
		}
		Long matches = jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM fare_family_includes WHERE fare_family = ? AND product_type = ?",
				Long.class, fareFamily, productType.name());
		return matches != null && matches > 0;
	}

	@Override
	public boolean isEmpty() {
		Long rows = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM fare_family_includes", Long.class);
		return rows == null || rows == 0;
	}

	@Override
	public Optional<RouteMeta> findByRoute(String route) {
		if (route == null) {
			return Optional.empty();
		}
		return jdbcTemplate.query("SELECT route, haul, market FROM route_meta WHERE route = ?",
				JdbcAncillaryReferenceData::mapRouteMeta, route).stream().findFirst();
	}

	@Override
	public List<RouteMeta> findAll() {
		return jdbcTemplate.query("SELECT route, haul, market FROM route_meta",
				JdbcAncillaryReferenceData::mapRouteMeta);
	}

	@Override
	public Instant offerTrackingSince() {
		List<Instant> values = jdbcTemplate.query(
				"SELECT value FROM app_config WHERE key = 'ancillary_offer_tracking_since'",
				(rs, rowNum) -> Instant.parse(rs.getString(1)));
		// No row means nothing has been declared, and the safest reading of that is that tracking
		// has always been on: it marks nothing UNTRACKED rather than quietly voiding the metric.
		return values.stream().findFirst().orElse(Instant.EPOCH);
	}

	private static RouteMeta mapRouteMeta(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
		return new RouteMeta(rs.getString("route"),
				RouteMeta.Haul.valueOf(rs.getString("haul")),
				RouteMeta.Market.valueOf(rs.getString("market")));
	}
}
