package com.journey.ancillary.infrastructure;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.List;

import com.journey.ancillary.domain.AncillaryBucketRefresher;
import com.journey.ancillary.domain.RefreshResult;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Recomputes {@code ancillary_daily_bucket} in PostgreSQL.
 *
 * <p>Uses {@code REFRESH MATERIALIZED VIEW CONCURRENTLY} so readers are never blocked — the unique
 * index created in V3 is what makes that form legal. CONCURRENTLY also cannot run inside a
 * transaction block, which rules out a transaction-scoped advisory lock; concurrency is therefore
 * guarded with a <em>session</em>-level advisory lock taken and released on one borrowed
 * connection. A run that cannot take the lock does nothing and says so, rather than queueing behind
 * a refresh that is already producing the same answer.
 *
 * <p>The method must never be wrapped in {@code @Transactional} for the same reason.
 */
public class PostgresAncillaryBucketRefresher implements AncillaryBucketRefresher {

	private static final Logger log = LoggerFactory.getLogger(PostgresAncillaryBucketRefresher.class);

	/** Arbitrary but fixed application-wide key identifying the bucket refresh. */
	static final long ADVISORY_LOCK_KEY = 8_241_017L;

	/**
	 * Order matters: the bucket joins to the outcome view, so classifying first means the counters
	 * are built from the same pass over history the rates are. Rebuilding them the other way round
	 * would leave a cell's rate one refresh ahead of its explanation.
	 */
	private static final List<String> REFRESH_SQL = List.of(
			"REFRESH MATERIALIZED VIEW CONCURRENTLY journey_product_outcome",
			"REFRESH MATERIALIZED VIEW CONCURRENTLY ancillary_daily_bucket");
	private static final String COUNT_SQL = "SELECT COUNT(*) FROM ancillary_daily_bucket";
	private static final String UPDATE_META_SQL = """
			UPDATE ancillary_bucket_meta
			   SET last_refreshed_at = ?, row_count = ?, duration_ms = ?
			 WHERE singleton""";
	private static final String READ_META_SQL =
			"SELECT last_refreshed_at, row_count, duration_ms FROM ancillary_bucket_meta WHERE singleton";

	private final JdbcTemplate jdbcTemplate;
	private final ApplicationEventPublisher eventPublisher;
	private final Clock clock;

	public PostgresAncillaryBucketRefresher(JdbcTemplate jdbcTemplate, ApplicationEventPublisher eventPublisher,
			Clock clock) {
		this.jdbcTemplate = jdbcTemplate;
		this.eventPublisher = eventPublisher;
		this.clock = clock;
	}

	@Override
	public RefreshResult refresh() {
		RefreshOutcome outcome = jdbcTemplate.execute(this::refreshOn);
		eventPublisher.publishEvent(new AncillaryBucketRefreshed(outcome.result().refreshedAt(),
				outcome.result().rowCount(), outcome.result().durationMs(), outcome.skipped()));
		return outcome.result();
	}

	private RefreshOutcome refreshOn(Connection connection) throws SQLException {
		if (!tryLock(connection)) {
			log.info("Ancillary bucket refresh already running elsewhere; skipping this run");
			return new RefreshOutcome(readMeta(connection), true);
		}
		try {
			long startedAtMillis = clock.millis();
			try (Statement statement = connection.createStatement()) {
				for (String sql : REFRESH_SQL) {
					statement.execute(sql);
				}
			}
			long rowCount = count(connection);
			Instant refreshedAt = clock.instant();
			long durationMs = clock.millis() - startedAtMillis;

			writeMeta(connection, refreshedAt, rowCount, durationMs);
			log.info("Ancillary bucket refreshed: {} rows in {} ms", rowCount, durationMs);
			return new RefreshOutcome(new RefreshResult(refreshedAt, rowCount, durationMs), false);
		}
		finally {
			unlock(connection);
		}
	}

	private boolean tryLock(Connection connection) throws SQLException {
		try (PreparedStatement statement = connection.prepareStatement("SELECT pg_try_advisory_lock(?)")) {
			statement.setLong(1, ADVISORY_LOCK_KEY);
			try (ResultSet rs = statement.executeQuery()) {
				return rs.next() && rs.getBoolean(1);
			}
		}
	}

	private void unlock(Connection connection) {
		try (PreparedStatement statement = connection.prepareStatement("SELECT pg_advisory_unlock(?)")) {
			statement.setLong(1, ADVISORY_LOCK_KEY);
			statement.execute();
		}
		catch (SQLException ex) {
			// The lock is session-scoped and the connection goes back to the pool, so a failure here
			// is worth knowing about but must not mask a refresh that already succeeded.
			log.warn("Failed to release the ancillary bucket refresh advisory lock", ex);
		}
	}

	private long count(Connection connection) throws SQLException {
		try (Statement statement = connection.createStatement();
				ResultSet rs = statement.executeQuery(COUNT_SQL)) {
			return rs.next() ? rs.getLong(1) : 0L;
		}
	}

	private void writeMeta(Connection connection, Instant refreshedAt, long rowCount, long durationMs)
			throws SQLException {
		try (PreparedStatement statement = connection.prepareStatement(UPDATE_META_SQL)) {
			statement.setTimestamp(1, Timestamp.from(refreshedAt));
			statement.setLong(2, rowCount);
			statement.setLong(3, durationMs);
			statement.executeUpdate();
		}
	}

	private RefreshResult readMeta(Connection connection) throws SQLException {
		try (Statement statement = connection.createStatement();
				ResultSet rs = statement.executeQuery(READ_META_SQL)) {
			if (!rs.next()) {
				return new RefreshResult(clock.instant(), 0L, 0L);
			}
			Timestamp lastRefreshedAt = rs.getTimestamp(1);
			return new RefreshResult(lastRefreshedAt == null ? clock.instant() : lastRefreshedAt.toInstant(),
					rs.getLong(2), rs.getLong(3));
		}
	}

	private record RefreshOutcome(RefreshResult result, boolean skipped) {
	}
}
