package com.monedasegura.decision.feature;

import com.monedasegura.decision.transaction.TransactionType;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Locale;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Computes the "recent facts" features with indexed aggregate queries over {@code transaction} and
 * {@code session_event}. Every window is {@code [occurredAt - w, occurredAt)}.
 */
@Component
public class PostgresRecentActivitySource implements RecentActivitySource {

	private static final double DEFAULT_MINUTES_SINCE_PREV = 10080.0;

	private static final double MAX_SPEED_KMH = 2000.0;

	private final JdbcClient jdbc;

	public PostgresRecentActivitySource(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	@Override
	public RecentActivity recentActivity(FeatureInput input) {
		Instant at = input.occurredAt();
		TransactionCounts counts = transactionCounts(input);
		Optional<PreviousTransaction> previous = previousTransaction(input);
		double minutesSincePrev = previous
			.map(prev -> Duration.between(prev.occurredAt(), at).toNanos() / 60e9)
			.orElse(DEFAULT_MINUTES_SINCE_PREV);
		double kmFromPrev = previous
			.map(prev -> Haversine.km(prev.latitude(), prev.longitude(), input.latitude(), input.longitude()))
			.orElse(0.0);
		SessionCounts sessions = sessionCounts(input);
		return new RecentActivity(counts.txCount5m(), counts.txCount1h(), counts.sameAmountCounterparty10m(),
				counts.spend24h(), minutesSincePrev, kmFromPrev, impliedSpeedKmh(kmFromPrev, minutesSincePrev),
				sessions.failedLogins1h(), sessions.passwordChanged24h());
	}

	private TransactionCounts transactionCounts(FeatureInput input) {
		String counterparty = normalizedCounterparty(input.counterparty());
		boolean matchesCounterparty = !counterparty.isEmpty() && input.type() != TransactionType.BALANCE_QUERY;
		Instant at = input.occurredAt();
		return jdbc.sql("""
				SELECT COUNT(*) FILTER (WHERE occurred_at >= :from5m) AS tx_count_5m,
				       COUNT(*) FILTER (WHERE occurred_at >= :from1h) AS tx_count_1h,
				       COUNT(*) FILTER (WHERE occurred_at >= :from10m
				                          AND type <> 'BALANCE_QUERY'
				                          AND amount = :amount
				                          AND counterparty IS NOT NULL
				                          AND lower(trim(counterparty)) <> ''
				                          AND lower(trim(counterparty)) = :counterparty) AS same_10m,
				       COALESCE(SUM(amount) FILTER (WHERE type <> 'BALANCE_QUERY'), 0) AS spend_24h
				FROM transaction
				WHERE customer_id = :customerId
				  AND occurred_at >= :from24h AND occurred_at < :at
				""" + FeatureSql.excludeTransaction(input))
			.param("customerId", input.customerId())
			.param("from5m", FeatureSql.utc(at.minus(Duration.ofMinutes(5))))
			.param("from10m", FeatureSql.utc(at.minus(Duration.ofMinutes(10))))
			.param("from1h", FeatureSql.utc(at.minus(Duration.ofHours(1))))
			.param("from24h", FeatureSql.utc(at.minus(Duration.ofHours(24))))
			.param("at", FeatureSql.utc(at))
			.param("amount", input.amount())
			.param("counterparty", counterparty)
			.param("excludeId", input.excludeTransactionId())
			.query((rs, row) -> new TransactionCounts(rs.getInt("tx_count_5m"), rs.getInt("tx_count_1h"),
					matchesCounterparty ? rs.getInt("same_10m") : 0, rs.getBigDecimal("spend_24h").doubleValue()))
			.single();
	}

	private Optional<PreviousTransaction> previousTransaction(FeatureInput input) {
		return jdbc.sql("""
				SELECT occurred_at, latitude, longitude
				FROM transaction
				WHERE customer_id = :customerId AND occurred_at < :at
				""" + FeatureSql.excludeTransaction(input) + """
				ORDER BY occurred_at DESC
				LIMIT 1
				""")
			.param("customerId", input.customerId())
			.param("at", FeatureSql.utc(input.occurredAt()))
			.param("excludeId", input.excludeTransactionId())
			.query((rs, row) -> new PreviousTransaction(rs.getObject("occurred_at", OffsetDateTime.class).toInstant(),
					rs.getDouble("latitude"), rs.getDouble("longitude")))
			.optional();
	}

	private SessionCounts sessionCounts(FeatureInput input) {
		Instant at = input.occurredAt();
		return jdbc.sql("""
				SELECT COUNT(*) FILTER (WHERE event_type = 'LOGIN_FAILED' AND occurred_at >= :from1h) AS failed_1h,
				       COUNT(*) FILTER (WHERE event_type = 'PASSWORD_CHANGED') > 0 AS password_changed_24h
				FROM session_event
				WHERE customer_id = :customerId
				  AND occurred_at >= :from24h AND occurred_at < :at
				""")
			.param("customerId", input.customerId())
			.param("from1h", FeatureSql.utc(at.minus(Duration.ofHours(1))))
			.param("from24h", FeatureSql.utc(at.minus(Duration.ofHours(24))))
			.param("at", FeatureSql.utc(at))
			.query((rs, row) -> new SessionCounts(rs.getInt("failed_1h"), rs.getBoolean("password_changed_24h")))
			.single();
	}

	private static double impliedSpeedKmh(double km, double minutes) {
		if (km == 0) {
			return 0.0;
		}
		if (minutes == 0) {
			return MAX_SPEED_KMH;
		}
		return Math.min(MAX_SPEED_KMH, km / (minutes / 60));
	}

	private static String normalizedCounterparty(String counterparty) {
		return counterparty == null ? "" : counterparty.trim().toLowerCase(Locale.ROOT);
	}

	private record TransactionCounts(int txCount5m, int txCount1h, int sameAmountCounterparty10m, double spend24h) {
	}

	private record PreviousTransaction(Instant occurredAt, double latitude, double longitude) {
	}

	private record SessionCounts(int failedLogins1h, boolean passwordChanged24h) {
	}

}
