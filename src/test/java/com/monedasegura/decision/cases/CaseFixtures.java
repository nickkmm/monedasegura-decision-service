package com.monedasegura.decision.cases;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Inserts customers, transactions, decisions, cases and session events straight into the database, so case tests
 * never call the scoring-service. Use it with {@code @Import(CaseFixtures.class)}.
 */
@TestComponent
public class CaseFixtures {

	public static final String FULL_NAME = "María Fernanda Gómez";

	public static final String DOCUMENT = "1144094821";

	public static final Instant NOW = Instant.parse("2026-11-01T12:00:00Z");

	private final JdbcClient jdbc;

	public CaseFixtures(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public UUID customer() {
		return jdbc.sql("""
				INSERT INTO customer (full_name, document_number, home_city, home_latitude, home_longitude)
				VALUES (?, ?, 'Cali', 3.4516, -76.5320) RETURNING id""")
			.param(FULL_NAME)
			.param(DOCUMENT)
			.query(UUID.class)
			.single();
	}

	public UUID device() {
		return jdbc.sql("INSERT INTO device (fingerprint, os) VALUES (?, 'ANDROID') RETURNING id")
			.param("fp-" + UUID.randomUUID())
			.query(UUID.class)
			.single();
	}

	public UUID transaction(UUID customerId, UUID deviceId, long amount, Instant occurredAt) {
		return jdbc.sql("""
				INSERT INTO transaction (customer_id, device_id, type, category, amount, latitude, longitude,
				    counterparty, source, scenario, idempotency_key, occurred_at)
				VALUES (?, ?, 'TRANSFER', 'shopping_net', ?, 3.4516, -76.5320, 'ACC-123456', 'SIMULATOR', 'NORMAL',
				    ?, ?)
				RETURNING id""")
			.param(customerId)
			.param(deviceId)
			.param(amount)
			.param(UUID.randomUUID().toString())
			.param(at(occurredAt))
			.query(UUID.class)
			.single();
	}

	/** An ORIGINAL decision with a matched hit of a seed rule; {@code score} null means degraded. */
	public UUID decision(UUID transactionId, String verdict, Double score) {
		UUID decisionId = jdbc.sql("""
				INSERT INTO decision (transaction_id, kind, verdict, score, degraded, features_json, latency_ms,
				    decided_at)
				VALUES (?, 'ORIGINAL', ?, ?, ?, '{"amount": 250000, "tx_count_1h": 2}'::jsonb, 42, ?)
				RETURNING id""")
			.param(transactionId)
			.param(verdict)
			.param(score)
			.param(score == null)
			.param(at(NOW))
			.query(UUID.class)
			.single();
		jdbc.sql("""
				INSERT INTO decision_rule_hit (decision_id, rule_version_id, matched, shadow)
				SELECT ?, v.id, true, false FROM rule_version v JOIN rule r ON r.id = v.rule_id
				WHERE r.code = 'SCORE_BLOCK' AND v.version = 1""").param(decisionId).update();
		return decisionId;
	}

	/** A decision with no rule hits, for tests that only read the decision's own columns. */
	public UUID decision(UUID transactionId, String kind, String verdict, boolean degraded, int latencyMs,
			Instant decidedAt) {
		return jdbc.sql("""
				INSERT INTO decision (transaction_id, kind, verdict, degraded, features_json, latency_ms, decided_at)
				VALUES (?, ?, ?, ?, '{"amount": 250000}'::jsonb, ?, ?)
				RETURNING id""")
			.param(transactionId)
			.param(kind)
			.param(verdict)
			.param(degraded)
			.param(latencyMs)
			.param(at(decidedAt))
			.query(UUID.class)
			.single();
	}

	public UUID fraudCase(UUID decisionId, String status, UUID assignedToId, Instant openedAt) {
		return jdbc.sql("""
				INSERT INTO fraud_case (decision_id, assigned_to_id, status, opened_at)
				VALUES (?, ?, ?, ?) RETURNING id""")
			.param(decisionId)
			.param(assignedToId)
			.param(status)
			.param(at(openedAt))
			.query(UUID.class)
			.single();
	}

	/** A case for a new customer's transaction: OPEN and unassigned unless {@code status} says otherwise. */
	public CreatedCase newCase(String verdict, Double score, String status, UUID assignedToId, Instant openedAt) {
		UUID customerId = customer();
		UUID transactionId = transaction(customerId, device(), 250_000, NOW);
		UUID decisionId = decision(transactionId, verdict, score);
		return new CreatedCase(fraudCase(decisionId, status, assignedToId, openedAt), transactionId, decisionId,
				customerId);
	}

	public CreatedCase newCase(String verdict, Double score) {
		return newCase(verdict, score, "OPEN", null, NOW);
	}

	public void sessionEvent(UUID customerId, UUID deviceId, Instant occurredAt) {
		jdbc.sql("""
				INSERT INTO session_event (customer_id, device_id, event_type, ip_address, idempotency_key,
				    occurred_at)
				VALUES (?, ?, 'LOGIN_OK', '10.0.0.1'::inet, ?, ?)""")
			.param(customerId)
			.param(deviceId)
			.param(UUID.randomUUID().toString())
			.param(at(occurredAt))
			.update();
	}

	public Map<String, Object> row(String table, UUID id) {
		return jdbc.sql("SELECT * FROM " + table + " WHERE id = ?").param(id).query().singleRow();
	}

	public void deleteAllCases() {
		jdbc.sql("DELETE FROM fraud_case").update();
	}

	private static OffsetDateTime at(Instant instant) {
		return instant.atOffset(ZoneOffset.UTC);
	}

	public record CreatedCase(UUID id, UUID transactionId, UUID decisionId, UUID customerId) {
	}

}
