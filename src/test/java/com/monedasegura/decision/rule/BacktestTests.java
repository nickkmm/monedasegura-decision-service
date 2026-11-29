package com.monedasegura.decision.rule;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.monedasegura.decision.TestcontainersConfiguration;
import com.monedasegura.decision.rbac.RoleCode;
import com.monedasegura.decision.rbac.TestAuth;
import com.monedasegura.decision.rbac.TestAuth.TestUser;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, TestAuth.class })
class BacktestTests {

	private static final Map<String, Object> BIG_AMOUNT = all(condition("amount", ">=", 100_000));

	private static final Map<String, Object> MANY_TX = all(condition("tx_count_1h", ">=", 5));

	private static final Map<String, Object> HIGH_SCORE = all(condition("score", ">=", 0.5));

	@Autowired
	private MockMvc mvc;

	@Autowired
	private TestAuth auth;

	@Autowired
	private JsonMapper json;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private ActiveRuleCache cache;

	private final List<String> createdCodes = new ArrayList<>();

	private final List<UUID> createdCustomers = new ArrayList<>();

	@BeforeEach
	void startWithoutCases() {
		jdbc.sql("DELETE FROM fraud_case").update();
	}

	@AfterEach
	void deleteCommittedRows() {
		jdbc.sql("DELETE FROM fraud_case").update();
		for (UUID customerId : createdCustomers) {
			jdbc.sql("""
					DELETE FROM decision_rule_hit WHERE decision_id IN
					    (SELECT d.id FROM decision d JOIN transaction t ON t.id = d.transaction_id
					     WHERE t.customer_id = :id)
					""").param("id", customerId).update();
			jdbc.sql("""
					DELETE FROM decision WHERE transaction_id IN (SELECT id FROM transaction WHERE customer_id = :id)
					""").param("id", customerId).update();
			jdbc.sql("DELETE FROM transaction WHERE customer_id = :id").param("id", customerId).update();
			jdbc.sql("DELETE FROM customer WHERE id = :id").param("id", customerId).update();
		}
		for (String code : createdCodes) {
			jdbc.sql("""
					DELETE FROM decision_rule_hit WHERE rule_version_id IN
					    (SELECT v.id FROM rule_version v JOIN rule r ON r.id = v.rule_id WHERE r.code = :code)
					""").param("code", code).update();
			jdbc.sql("DELETE FROM rule_version WHERE rule_id IN (SELECT id FROM rule WHERE code = :code)")
				.param("code", code)
				.update();
			jdbc.sql("DELETE FROM rule WHERE code = :code").param("code", code).update();
		}
		cache.invalidate();
	}

	@Test
	void countsTheCandidateNextToTheActiveVersionAndStoresTheResult() throws Exception {
		TestUser author = auth.createUser(RoleCode.RISK_LEAD);
		TestUser approver = auth.createUser(RoleCode.RISK_LEAD);
		TestUser analyst = auth.createUser(RoleCode.ANALYST);

		// Version 1 becomes ACTIVE through the HTTP lifecycle, backtested before any case exists.
		String ruleId = createRule(author, BIG_AMOUNT);
		assertOk(send(post(versionPath(ruleId, 1) + "/shadow"), author, null));
		insertShadowHit(versionId(ruleId, 1));
		assertOk(send(post(versionPath(ruleId, 1) + "/backtest"), author, null));
		assertOk(send(post(versionPath(ruleId, 1) + "/submit"), author, null));
		assertOk(send(post(versionPath(ruleId, 1) + "/approve"), approver, null));
		assertOk(send(post("/api/v1/rules/" + ruleId + "/versions"), author,
				json.writeValueAsString(Map.of("condition", MANY_TX, "action", "REVIEW"))), 201);

		// v2 (tx_count_1h >= 5) flags A and C; v1 (amount >= 100000) flags only A.
		resolvedCase("CONFIRMED_FRAUD", Map.of("amount", 200_000, "tx_count_1h", 6), 0.9);
		resolvedCase("CONFIRMED_FRAUD", Map.of("amount", 50_000, "tx_count_1h", 1), 0.2);
		resolvedCase("DISMISSED", Map.of("amount", 50_000, "tx_count_1h", 7), 0.3);
		resolvedCase("DISMISSED", Map.of("amount", 40_000, "tx_count_1h", 0), 0.1);

		MockHttpServletResponse response = send(post(versionPath(ruleId, 2) + "/backtest"), author, null);
		JsonNode backtest = assertOk(response);
		assertThat(response.getContentType()).startsWith(MediaType.APPLICATION_JSON_VALUE);
		assertThat(backtest.get("casesEvaluated").asLong()).isEqualTo(4);
		assertCounts(backtest.get("candidate"), 1, 1, 1, 1);
		assertCounts(backtest.get("active"), 1, 0, 1, 2);
		assertThat(Instant.parse(backtest.get("runAt").asString())).isBeforeOrEqualTo(Instant.now());

		// Stored: the GET returns the same backtest and the row has the four keys.
		JsonNode stored = body(send(get(versionPath(ruleId, 2)), analyst, null)).get("backtest");
		assertThat(stored).isEqualTo(backtest);
		assertThat(jdbc.sql("SELECT jsonb_object_keys(backtest_json) FROM rule_version WHERE id = :id")
			.param("id", versionId(ruleId, 2))
			.query(String.class)
			.list()).containsExactlyInAnyOrder("runAt", "casesEvaluated", "candidate", "active");

		// An ACTIVE version cannot be backtested and keeps its stored backtest.
		String before = backtestJson(ruleId, 1);
		assertProblem(send(post(versionPath(ruleId, 1) + "/backtest"), author, null), 409);
		assertThat(backtestJson(ruleId, 1)).isEqualTo(before);
	}

	@Test
	void withoutAnActiveVersionActiveIsNullAndOnlyResolvedCasesCount() throws Exception {
		TestUser author = auth.createUser(RoleCode.RISK_LEAD);
		String ruleId = createRule(author, BIG_AMOUNT);
		resolvedCase("CONFIRMED_FRAUD", Map.of("amount", 200_000), 0.9);
		resolvedCase("DISMISSED", Map.of("amount", 1_000), 0.1);
		insertCase("OPEN", null, Map.of("amount", 200_000), 0.9);
		insertCase("IN_REVIEW", null, Map.of("amount", 200_000), 0.9);
		insertCase("RESOLVED", null, Map.of("amount", 200_000), 0.9);

		MockHttpServletResponse response = send(post(versionPath(ruleId, 1) + "/backtest"), author, null);
		JsonNode backtest = assertOk(response);
		assertThat(backtest.get("casesEvaluated").asLong()).isEqualTo(2);
		assertCounts(backtest.get("candidate"), 1, 0, 0, 1);
		assertThat(backtest.has("active")).isTrue();
		assertThat(backtest.get("active").isNull()).isTrue();
		assertThat(response.getContentAsString()).contains("\"active\":null");
		JsonNode stored = body(send(get(versionPath(ruleId, 1)), author, null)).get("backtest");
		assertThat(stored.has("active") && stored.get("active").isNull()).isTrue();
	}

	@Test
	void aNullScoreNeverMatchesAScoreCondition() throws Exception {
		TestUser author = auth.createUser(RoleCode.RISK_LEAD);
		String ruleId = createRule(author, HIGH_SCORE);
		resolvedCase("CONFIRMED_FRAUD", Map.of("amount", 1_000), 0.9);
		resolvedCase("CONFIRMED_FRAUD", Map.of("amount", 1_000), null);
		resolvedCase("DISMISSED", Map.of("amount", 1_000), null);

		JsonNode backtest = assertOk(send(post(versionPath(ruleId, 1) + "/backtest"), author, null));
		assertThat(backtest.get("casesEvaluated").asLong()).isEqualTo(3);
		assertCounts(backtest.get("candidate"), 1, 0, 1, 1);
	}

	@Test
	void aBacktestLetsAShadowVersionBeSubmittedAndPendingVersionsAreRefused() throws Exception {
		TestUser author = auth.createUser(RoleCode.RISK_LEAD);
		String ruleId = createRule(author, BIG_AMOUNT);
		resolvedCase("CONFIRMED_FRAUD", Map.of("amount", 200_000), 0.9);
		assertOk(send(post(versionPath(ruleId, 1) + "/shadow"), author, null));
		insertShadowHit(versionId(ruleId, 1));

		JsonNode backtest = assertOk(send(post(versionPath(ruleId, 1) + "/backtest"), author, null));
		assertCounts(backtest.get("candidate"), 1, 0, 0, 0);
		JsonNode submitted = assertOk(send(post(versionPath(ruleId, 1) + "/submit"), author, null));
		assertThat(submitted.get("status").asString()).isEqualTo("PENDING_APPROVAL");

		String before = backtestJson(ruleId, 1);
		assertProblem(send(post(versionPath(ruleId, 1) + "/backtest"), author, null), 409);
		assertThat(backtestJson(ruleId, 1)).isEqualTo(before);
	}

	@Test
	void readsTheCasesInPages() throws Exception {
		TestUser author = auth.createUser(RoleCode.RISK_LEAD);
		String ruleId = createRule(author, BIG_AMOUNT);
		int total = BacktestService.PAGE_SIZE * 2 + 7;
		UUID customerId = customer();
		// Case i is a confirmed fraud when i % 3 == 0 and has a big amount when i % 2 == 0.
		jdbc.sql("""
				WITH tx AS (
				    INSERT INTO transaction (customer_id, type, amount, latitude, longitude, source, idempotency_key,
				                             occurred_at)
				    SELECT :customerId, 'DEBIT', i, 3.45, -76.53, 'SEED_DATASET', gen_random_uuid()::text, now()
				    FROM generate_series(1, :total) AS i
				    RETURNING id, amount AS i
				), d AS (
				    INSERT INTO decision (transaction_id, kind, verdict, features_json, latency_ms, decided_at)
				    SELECT id, 'ORIGINAL', 'APPROVE',
				           jsonb_build_object('amount', CASE WHEN i % 2 = 0 THEN 200000 ELSE 1000 END), 10, now()
				    FROM tx
				    RETURNING id, transaction_id
				)
				INSERT INTO fraud_case (decision_id, status, label, opened_at, resolved_at)
				SELECT d.id, 'RESOLVED', CASE WHEN tx.i % 3 = 0 THEN 'CONFIRMED_FRAUD' ELSE 'DISMISSED' END, now(),
				       now()
				FROM d JOIN tx ON tx.id = d.transaction_id
				""").param("customerId", customerId).param("total", total).update();
		long tp = 0;
		long fp = 0;
		long fn = 0;
		long tn = 0;
		for (int i = 1; i <= total; i++) {
			boolean positive = i % 3 == 0;
			boolean flagged = i % 2 == 0;
			if (flagged && positive) {
				tp++;
			}
			else if (flagged) {
				fp++;
			}
			else if (positive) {
				fn++;
			}
			else {
				tn++;
			}
		}

		JsonNode backtest = assertOk(send(post(versionPath(ruleId, 1) + "/backtest"), author, null));
		assertThat(backtest.get("casesEvaluated").asLong()).isEqualTo(total);
		assertCounts(backtest.get("candidate"), tp, fp, fn, tn);
	}

	@Test
	void refusesCallersWithoutRuleWriteAndUnknownRulesOrVersions() throws Exception {
		TestUser author = auth.createUser(RoleCode.RISK_LEAD);
		TestUser analyst = auth.createUser(RoleCode.ANALYST);
		String ruleId = createRule(author, BIG_AMOUNT);

		assertProblem(send(post(versionPath(ruleId, 1) + "/backtest"), analyst, null), 403);
		assertThat(backtestJson(ruleId, 1)).isNull();

		MockHttpServletResponse unknownRule = send(post(versionPath(UUID.randomUUID().toString(), 1) + "/backtest"),
				author, null);
		assertProblem(unknownRule, 404);
		assertThat(body(unknownRule).get("detail").asString()).isEqualTo("Rule not found");
		MockHttpServletResponse unknownVersion = send(post(versionPath(ruleId, 99) + "/backtest"), author, null);
		assertProblem(unknownVersion, 404);
		assertThat(body(unknownVersion).get("detail").asString()).isEqualTo("Rule version not found");
	}

	private String createRule(TestUser caller, Map<String, Object> condition) throws Exception {
		String code = "TEST_" + UUID.randomUUID().toString().replace("-", "").substring(0, 20).toUpperCase(Locale.ROOT);
		createdCodes.add(code);
		String body = json.writeValueAsString(
				Map.of("code", code, "name", "Rule " + code, "condition", condition, "action", "REVIEW"));
		return assertOk(send(post("/api/v1/rules"), caller, body), 201).get("id").asString();
	}

	private void resolvedCase(String label, Map<String, Object> features, Double score) throws Exception {
		insertCase("RESOLVED", label, features, score);
	}

	private void insertCase(String status, String label, Map<String, Object> features, Double score)
			throws Exception {
		UUID decisionId = decision(transaction(customer()), json.writeValueAsString(features), score);
		jdbc.sql("""
				INSERT INTO fraud_case (decision_id, status, label, opened_at, resolved_at)
				VALUES (:decisionId, :status, :label, now(), CASE WHEN :status = 'RESOLVED' THEN now() END)
				""").param("decisionId", decisionId).param("status", status).param("label", label).update();
	}

	private void insertShadowHit(UUID versionId) {
		UUID decisionId = decision(transaction(customer()), "{}", 0.1);
		jdbc.sql("""
				INSERT INTO decision_rule_hit (decision_id, rule_version_id, matched, shadow)
				VALUES (:decisionId, :versionId, true, true)
				""").param("decisionId", decisionId).param("versionId", versionId).update();
	}

	private UUID customer() {
		UUID customerId = jdbc.sql("""
				INSERT INTO customer (full_name, document_number, home_city, home_latitude, home_longitude)
				VALUES ('Backtest Test', '000', 'Cali', 3.45, -76.53) RETURNING id
				""").query(UUID.class).single();
		createdCustomers.add(customerId);
		return customerId;
	}

	private UUID transaction(UUID customerId) {
		return jdbc.sql("""
				INSERT INTO transaction (customer_id, type, amount, latitude, longitude, source, idempotency_key,
				                         occurred_at)
				VALUES (:customerId, 'DEBIT', 1000, 3.45, -76.53, 'SEED_DATASET', :key, :at) RETURNING id
				""")
			.param("customerId", customerId)
			.param("key", UUID.randomUUID().toString())
			.param("at", Timestamp.from(Instant.now()))
			.query(UUID.class)
			.single();
	}

	/** A decision with the given features; a null {@code score} is a degraded decision. */
	private UUID decision(UUID transactionId, String features, Double score) {
		return jdbc.sql("""
				INSERT INTO decision (transaction_id, kind, verdict, score, degraded, features_json, latency_ms,
				                      decided_at)
				VALUES (:transactionId, 'ORIGINAL', 'REVIEW', :score, :degraded, CAST(:features AS jsonb), 10, now())
				RETURNING id
				""")
			.param("transactionId", transactionId)
			.param("score", score)
			.param("degraded", score == null)
			.param("features", features)
			.query(UUID.class)
			.single();
	}

	private UUID versionId(String ruleId, int version) {
		return jdbc.sql("SELECT id FROM rule_version WHERE rule_id = :ruleId AND version = :version")
			.param("ruleId", UUID.fromString(ruleId))
			.param("version", version)
			.query(UUID.class)
			.single();
	}

	private String backtestJson(String ruleId, int version) {
		return jdbc.sql("SELECT backtest_json::text FROM rule_version WHERE rule_id = :ruleId AND version = :version")
			.param("ruleId", UUID.fromString(ruleId))
			.param("version", version)
			.query(String.class)
			.optional()
			.orElse(null);
	}

	private static Map<String, Object> all(Map<String, Object> condition) {
		return Map.of("all", List.of(condition));
	}

	private static Map<String, Object> condition(String feature, String op, Object value) {
		return Map.of("feature", feature, "op", op, "value", value);
	}

	private static String versionPath(String ruleId, int version) {
		return "/api/v1/rules/" + ruleId + "/versions/" + version;
	}

	private static void assertCounts(JsonNode counts, long tp, long fp, long fn, long tn) {
		assertThat(counts.get("truePositives").asLong()).as("truePositives").isEqualTo(tp);
		assertThat(counts.get("falsePositives").asLong()).as("falsePositives").isEqualTo(fp);
		assertThat(counts.get("falseNegatives").asLong()).as("falseNegatives").isEqualTo(fn);
		assertThat(counts.get("trueNegatives").asLong()).as("trueNegatives").isEqualTo(tn);
	}

	private MockHttpServletResponse send(MockHttpServletRequestBuilder request, TestUser caller, String body)
			throws Exception {
		request.contextPath("/api/v1");
		request.header(HttpHeaders.AUTHORIZATION, caller.authorization());
		if (body != null) {
			request.contentType(MediaType.APPLICATION_JSON).content(body);
		}
		return mvc.perform(request).andReturn().getResponse();
	}

	private JsonNode body(MockHttpServletResponse response) throws Exception {
		return json.readTree(response.getContentAsString());
	}

	private JsonNode assertOk(MockHttpServletResponse response) throws Exception {
		return assertOk(response, 200);
	}

	private JsonNode assertOk(MockHttpServletResponse response, int status) throws Exception {
		assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(status);
		return body(response);
	}

	private void assertProblem(MockHttpServletResponse response, int status) throws Exception {
		assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(status);
		assertThat(response.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		assertThat(body(response).get("status").asInt()).isEqualTo(status);
	}

}
