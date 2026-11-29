package com.monedasegura.decision.model;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Seeds {@code model_version} rows: v1 RETIRED, v2 ACTIVE (no trainer, no quality gate) and v3 CANDIDATE (trained
 * by a user, with a quality gate), with increasing {@code trained_at}.
 */
final class ModelFixtures {

	static final String METRICS = """
			{"prAuc":0.71,"rocAuc":0.9,"precision":0.6,"recall":0.55,"rows":1000,"positives":100,
			"featureImportance":{"amount_vs_avg_30d":0.5,"is_new_device":0.3,"tx_count_1h":0.2}}""";

	static final String METRICS_WITH_GATE = """
			{"prAuc":0.74,"precision":0.62,"recall":0.58,"rows":1100,"positives":110,
			"featureImportance":{"amount_vs_avg_30d":0.45,"is_new_device":0.35,"tx_count_1h":0.2},
			"qualityGate":{"passed":false,"checks":[
			{"name":"MIN_NEW_LABELS","passed":true,"detail":"120 new labels"},
			{"name":"PR_AUC_NOT_WORSE","passed":true},
			{"name":"RECALL_NOT_WORSE","passed":false,"detail":"recall dropped 0.03"}]}}""";

	private final JdbcTemplate jdbc;

	ModelFixtures(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	Seeded seed(UUID trainerId) {
		jdbc.update("DELETE FROM model_version");
		Instant now = Instant.now();
		UUID v1 = insert(null, "v1", "SCHEDULED", METRICS, "RETIRED", now.minusSeconds(300));
		UUID v2 = insert(null, "v2", "SCHEDULED", METRICS, "ACTIVE", now.minusSeconds(200));
		UUID v3 = insert(trainerId, "v3", "MANUAL", METRICS_WITH_GATE, "CANDIDATE", now.minusSeconds(100));
		return new Seeded(v1, v2, v3);
	}

	UUID insert(UUID trainerId, String version, String trigger, String metrics, String status, Instant trainedAt) {
		UUID id = UUID.randomUUID();
		jdbc.update("""
				INSERT INTO model_version (id, trained_by_id, version, trigger, algorithm, metrics_json, artifact_uri,
				    artifact_sha256, status, trained_at)
				VALUES (?, ?, ?, ?, 'LIGHTGBM', ?::jsonb, ?, ?, ?, ?)""", id, trainerId, version, trigger, metrics,
				artifactUri(version), sha256(version), status, Timestamp.from(trainedAt));
		return id;
	}

	String status(UUID id) {
		return jdbc.queryForObject("SELECT status FROM model_version WHERE id = ?", String.class, id);
	}

	int activeCount() {
		return jdbc.queryForObject("SELECT count(*) FROM model_version WHERE status = 'ACTIVE'", Integer.class);
	}

	static String artifactUri(String version) {
		return "s3://models/" + version + "/model.txt";
	}

	static String sha256(String version) {
		return (version + "0".repeat(64)).substring(0, 64);
	}

	record Seeded(UUID v1, UUID v2, UUID v3) {

	}

}
