package com.journey.ancillary.infrastructure;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.journey.airlinejourney.domain.journeyevent.ProductType;
import com.journey.airlinejourney.domain.journeyevent.SalesChannel;
import com.journey.ancillary.domain.AncillaryBucket;
import com.journey.ancillary.domain.AncillaryBucketRepository;
import com.journey.ancillary.domain.AttachRateQuery;
import com.journey.ancillary.domain.DtdBand;
import com.journey.ancillary.domain.OutcomeCounts;

import org.springframework.jdbc.core.JdbcTemplate;

/**
 * PostgreSQL adapter: reads {@code ancillary_daily_bucket} and its freshness marker.
 *
 * <p>Deliberately JDBC rather than JPA. A materialized view is not a table in
 * {@code information_schema}, so mapping it as an entity would require relaxing Hibernate's schema
 * validation for the whole application, and the module would have to join the journey module's JPA
 * wiring. The view is a flat, read-only projection with no identity and no lifecycle, so there is
 * nothing an entity would buy; the filters are open-ended enough that assembling them as SQL is
 * also plainer than the Criteria equivalent.
 *
 * <p>Aggregation stays out of here: rows come back at the view's grain and
 * {@code AttachRateService} collapses them, so both profiles share one aggregation implementation.
 */
public class JdbcAncillaryBucketRepository implements AncillaryBucketRepository {

	private static final String BASE_SQL = """
			SELECT route, dtd, dtd_band, bucket_date, product_type, sales_channel,
			       searches, bookings, attached_bookings, attached_units,
			       bought, included_in_fare, removed_after_pay_fail, added_removed,
			       shown_not_added, not_shown, untracked,
			       basket_adds, basket_removes, avg_price, currency
			  FROM ancillary_daily_bucket
			 WHERE bucket_date BETWEEN ? AND ?""";

	private static final String ORDER_BY = " ORDER BY route, dtd, bucket_date, product_type, sales_channel";

	private static final String LAST_REFRESHED_SQL =
			"SELECT last_refreshed_at FROM ancillary_bucket_meta WHERE singleton";

	private final JdbcTemplate jdbcTemplate;

	public JdbcAncillaryBucketRepository(JdbcTemplate jdbcTemplate) {
		this.jdbcTemplate = jdbcTemplate;
	}

	@Override
	public List<AncillaryBucket> find(AttachRateQuery query) {
		if (query == null) {
			throw new IllegalArgumentException("query cannot be null");
		}

		StringBuilder sql = new StringBuilder(BASE_SQL);
		List<Object> arguments = new ArrayList<>();
		arguments.add(java.sql.Date.valueOf(query.from()));
		arguments.add(java.sql.Date.valueOf(query.to()));

		appendInClause(sql, arguments, "route", query.routes());
		appendInClause(sql, arguments, "product_type", query.productTypes().stream().map(Enum::name).toList());
		appendInClause(sql, arguments, "sales_channel", query.salesChannels().stream().map(Enum::name).toList());

		sql.append(ORDER_BY);
		return jdbcTemplate.query(sql.toString(), JdbcAncillaryBucketRepository::mapRow, arguments.toArray());
	}

	@Override
	public Optional<Instant> lastRefreshedAt() {
		List<Instant> timestamps = jdbcTemplate.query(LAST_REFRESHED_SQL,
				(rs, rowNum) -> rs.getObject(1, java.time.OffsetDateTime.class) == null
						? null
						: rs.getObject(1, java.time.OffsetDateTime.class).toInstant());
		return timestamps.stream().filter(java.util.Objects::nonNull).findFirst();
	}

	/** An empty filter means "every value", so the clause is omitted rather than made unsatisfiable. */
	private void appendInClause(StringBuilder sql, List<Object> arguments, String column, List<String> values) {
		if (values.isEmpty()) {
			return;
		}
		sql.append(" AND ").append(column).append(" IN (")
				.append(String.join(", ", java.util.Collections.nCopies(values.size(), "?")))
				.append(')');
		arguments.addAll(values);
	}

	private static AncillaryBucket mapRow(ResultSet rs, int rowNum) throws SQLException {
		int dtd = rs.getInt("dtd");
		BigDecimal avgPrice = rs.getBigDecimal("avg_price");
		return new AncillaryBucket(
				rs.getString("route"),
				dtd,
				DtdBand.fromLabel(rs.getString("dtd_band")),
				rs.getObject("bucket_date", java.time.LocalDate.class),
				ProductType.valueOf(rs.getString("product_type")),
				salesChannel(rs.getString("sales_channel")),
				rs.getLong("searches"),
				rs.getLong("bookings"),
				rs.getLong("attached_bookings"),
				rs.getLong("attached_units"),
				new OutcomeCounts(
						rs.getLong("bought"),
						rs.getLong("included_in_fare"),
						rs.getLong("removed_after_pay_fail"),
						rs.getLong("added_removed"),
						rs.getLong("shown_not_added"),
						rs.getLong("not_shown"),
						rs.getLong("untracked")),
				rs.getLong("basket_adds"),
				rs.getLong("basket_removes"),
				avgPrice,
				rs.getString("currency"));
	}

	/**
	 * The channel is stored as whatever the payload carried. A value this build does not know is
	 * mapped to {@code UNKNOWN} rather than failing the whole request: a channel added by a newer
	 * producer should not take the dashboard down.
	 */
	private static SalesChannel salesChannel(String value) {
		if (value == null) {
			return SalesChannel.UNKNOWN;
		}
		try {
			return SalesChannel.valueOf(value);
		}
		catch (IllegalArgumentException ex) {
			return SalesChannel.UNKNOWN;
		}
	}
}
