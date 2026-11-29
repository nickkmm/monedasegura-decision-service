package com.monedasegura.decision.feature;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Computes the customer and device features from Postgres: the fixed rows by id and the indexed
 * history queries over the last 30 days. Every window is {@code [occurredAt - 30 d, occurredAt)}.
 */
@Component
public class ProfileFeatures {

	private static final Duration WINDOW_30D = Duration.ofDays(30);

	private static final double NANOS_PER_DAY = Duration.ofDays(1).toNanos();

	private final JdbcClient jdbc;

	public ProfileFeatures(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public Profile profile(FeatureInput input) {
		CustomerRow customer = jdbc.sql("""
				SELECT home_latitude, home_longitude, created_at
				FROM customer
				WHERE id = :customerId
				""")
			.param("customerId", input.customerId())
			.query((rs, row) -> new CustomerRow(rs.getDouble("home_latitude"), rs.getDouble("home_longitude"),
					rs.getObject("created_at", OffsetDateTime.class).toInstant()))
			.optional()
			.orElseThrow(() -> new IllegalArgumentException("Unknown customer " + input.customerId()));
		double kmFromHome = Haversine.km(customer.homeLatitude(), customer.homeLongitude(), input.latitude(),
				input.longitude());
		double accountAgeDays = days(customer.createdAt(), input.occurredAt());
		double amountVsAvg30d = amountVsAvg30d(input);
		if (input.deviceId() == null) {
			return new Profile(kmFromHome, accountAgeDays, 0.0, amountVsAvg30d, true, 1);
		}
		double deviceAgeDays = deviceFirstSeenAt(input.deviceId())
			.map(firstSeenAt -> days(firstSeenAt, input.occurredAt()))
			.orElse(0.0);
		return new Profile(kmFromHome, accountAgeDays, deviceAgeDays, amountVsAvg30d, isNewDevice(input),
				customersOnDevice(input));
	}

	private double amountVsAvg30d(FeatureInput input) {
		BigDecimal average = jdbc.sql("""
				SELECT COALESCE(AVG(amount), 0)
				FROM transaction
				WHERE customer_id = :customerId
				  AND occurred_at >= :from AND occurred_at < :at
				  AND type <> 'BALANCE_QUERY'
				""" + FeatureSql.excludeTransaction(input))
			.param("customerId", input.customerId())
			.param("from", FeatureSql.utc(input.occurredAt().minus(WINDOW_30D)))
			.param("at", FeatureSql.utc(input.occurredAt()))
			.param("excludeId", input.excludeTransactionId())
			.query(BigDecimal.class)
			.single();
		if (average.signum() == 0) {
			return 1.0;
		}
		return input.amount().doubleValue() / average.doubleValue();
	}

	private Optional<Instant> deviceFirstSeenAt(UUID deviceId) {
		return jdbc.sql("SELECT first_seen_at FROM device WHERE id = :deviceId")
			.param("deviceId", deviceId)
			.query((rs, row) -> rs.getObject("first_seen_at", OffsetDateTime.class).toInstant())
			.optional();
	}

	private boolean isNewDevice(FeatureInput input) {
		boolean seen = jdbc.sql("""
				SELECT EXISTS (SELECT 1 FROM transaction
				               WHERE customer_id = :customerId AND device_id = :deviceId AND occurred_at < :at
				""" + FeatureSql.excludeTransaction(input) + """
				              )
				    OR EXISTS (SELECT 1 FROM session_event
				               WHERE customer_id = :customerId AND device_id = :deviceId AND occurred_at < :at)
				""")
			.param("customerId", input.customerId())
			.param("deviceId", input.deviceId())
			.param("at", FeatureSql.utc(input.occurredAt()))
			.param("excludeId", input.excludeTransactionId())
			.query(Boolean.class)
			.single();
		return !seen;
	}

	private int customersOnDevice(FeatureInput input) {
		return jdbc.sql("""
				SELECT COUNT(DISTINCT customer_id)
				FROM (SELECT CAST(:customerId AS uuid) AS customer_id
				      UNION ALL
				      SELECT customer_id FROM transaction
				      WHERE device_id = :deviceId AND occurred_at >= :from AND occurred_at < :at
				""" + FeatureSql.excludeTransaction(input) + """
				      UNION ALL
				      SELECT customer_id FROM session_event
				      WHERE device_id = :deviceId AND occurred_at >= :from AND occurred_at < :at) customers
				""")
			.param("customerId", input.customerId())
			.param("deviceId", input.deviceId())
			.param("from", FeatureSql.utc(input.occurredAt().minus(WINDOW_30D)))
			.param("at", FeatureSql.utc(input.occurredAt()))
			.param("excludeId", input.excludeTransactionId())
			.query(Integer.class)
			.single();
	}

	private static double days(Instant from, Instant to) {
		return Math.max(0, Duration.between(from, to).toNanos() / NANOS_PER_DAY);
	}

	public record Profile(
			double kmFromHome,
			double accountAgeDays,
			double deviceAgeDays,
			double amountVsAvg30d,
			boolean isNewDevice,
			int customersOnDevice) {
	}

	private record CustomerRow(double homeLatitude, double homeLongitude, Instant createdAt) {
	}

}
