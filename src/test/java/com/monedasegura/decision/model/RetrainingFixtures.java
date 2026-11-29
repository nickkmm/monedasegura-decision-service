package com.monedasegura.decision.model;

import com.monedasegura.decision.feature.FeatureCatalog;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.databind.json.JsonMapper;

/**
 * Inserts what retraining reads: customers, seed transactions and cases whose decisions hold a full feature vector.
 */
final class RetrainingFixtures {

	private final JdbcClient jdbc;

	private final JsonMapper json;

	RetrainingFixtures(JdbcClient jdbc, JsonMapper json) {
		this.jdbc = jdbc;
		this.json = json;
	}

	/** Removes every case, model version and seed transaction (with its decisions). */
	void clean() {
		jdbc.sql("DELETE FROM fraud_case").update();
		jdbc.sql("""
				DELETE FROM decision_rule_hit WHERE decision_id IN (SELECT d.id FROM decision d
				    JOIN transaction t ON t.id = d.transaction_id WHERE t.source = 'SEED_DATASET')""").update();
		jdbc.sql("""
				DELETE FROM decision WHERE transaction_id IN (SELECT id FROM transaction
				    WHERE source = 'SEED_DATASET')""").update();
		jdbc.sql("DELETE FROM transaction WHERE source = 'SEED_DATASET'").update();
		jdbc.sql("DELETE FROM model_version").update();
	}

	UUID customer() {
		return jdbc.sql("""
				INSERT INTO customer (full_name, document_number, home_city, home_latitude, home_longitude)
				VALUES ('Seed Customer', '1000000001', 'Cali', 3.4516, -76.5320) RETURNING id""")
			.query(UUID.class)
			.single();
	}

	UUID seedTransaction(UUID customerId, String type, String scenario, long amount, Instant occurredAt) {
		return jdbc.sql("""
				INSERT INTO transaction (customer_id, type, category, amount, latitude, longitude, source, scenario,
				    idempotency_key, occurred_at)
				VALUES (?, ?, 'shopping_net', ?, 3.4516, -76.5320, 'SEED_DATASET', ?, ?, ?) RETURNING id""")
			.param(customerId)
			.param(type)
			.param(amount)
			.param(scenario)
			.param(UUID.randomUUID().toString())
			.param(at(occurredAt))
			.query(UUID.class)
			.single();
	}

	/** A simulator transaction with an ORIGINAL decision whose features are {@code features(seed)}. */
	Transaction decidedTransaction(int seed) {
		UUID transactionId = jdbc.sql("""
				INSERT INTO transaction (customer_id, device_id, type, category, amount, latitude, longitude, source,
				    scenario, idempotency_key, occurred_at)
				VALUES (?, ?, 'TRANSFER', 'shopping_net', 1000, 3.4516, -76.5320, 'SIMULATOR', 'NORMAL', ?, now())
				RETURNING id""")
			.param(customer())
			.param(device())
			.param(UUID.randomUUID().toString())
			.query(UUID.class)
			.single();
		return new Transaction(transactionId, decision(transactionId, "ORIGINAL", seed));
	}

	UUID decision(UUID transactionId, String kind, int seed) {
		return jdbc.sql("""
				INSERT INTO decision (transaction_id, kind, verdict, score, degraded, features_json, latency_ms,
				    decided_at)
				VALUES (?, ?, 'REVIEW', 0.5, false, ?::jsonb, 42, now()) RETURNING id""")
			.param(transactionId)
			.param(kind)
			.param(json.writeValueAsString(features(seed)))
			.query(UUID.class)
			.single();
	}

	/** A case on {@code decisionId}; RESOLVED cases get {@code label} and {@code resolvedAt}. */
	UUID fraudCase(UUID decisionId, String status, String label, Instant resolvedAt) {
		return jdbc.sql("""
				INSERT INTO fraud_case (decision_id, status, label, opened_at, resolved_at)
				VALUES (?, ?, ?, now(), ?) RETURNING id""")
			.param(decisionId)
			.param(status)
			.param(label)
			.param(resolvedAt == null ? null : at(resolvedAt))
			.query(UUID.class)
			.single();
	}

	/** A RESOLVED case on a new decided transaction. */
	void resolvedCase(String label, Instant resolvedAt) {
		fraudCase(decidedTransaction(1).decisionId(), "RESOLVED", label, resolvedAt);
	}

	Map<String, Object> featuresJson(UUID decisionId) {
		String text = jdbc.sql("SELECT features_json::text FROM decision WHERE id = ?")
			.param(decisionId)
			.query(String.class)
			.single();
		return json.readValue(text, Map.class);
	}

	/** A full 19-feature vector with distinct values derived from {@code seed}. */
	static Map<String, Object> features(int seed) {
		Map<String, Object> features = new LinkedHashMap<>();
		int i = 0;
		for (String name : FeatureCatalog.vectorNames()) {
			features.put(name, seed * 100 + i++);
		}
		return features;
	}

	private UUID device() {
		return jdbc.sql("INSERT INTO device (fingerprint, os) VALUES (?, 'ANDROID') RETURNING id")
			.param("fp-" + UUID.randomUUID())
			.query(UUID.class)
			.single();
	}

	private static OffsetDateTime at(Instant instant) {
		return instant.atOffset(ZoneOffset.UTC);
	}

	record Transaction(UUID id, UUID decisionId) {

	}

}
