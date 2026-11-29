package com.monedasegura.decision.rule;

import static com.monedasegura.decision.rule.RuleFixtures.vector;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.monedasegura.decision.TestcontainersConfiguration;
import com.monedasegura.decision.decision.Verdict;
import com.monedasegura.decision.rbac.RoleCode;
import com.monedasegura.decision.rbac.TestAuth;
import com.monedasegura.decision.rbac.TestAuth.TestUser;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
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
class RuleLifecycleTests {

	private static final Map<String, Object> NIGHT = Map.of("all",
			List.of(Map.of("feature", "is_night", "op", "=", "value", true)));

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

	@Autowired
	private RuleEvaluator evaluator;

	private final List<String> createdCodes = new ArrayList<>();

	private final List<UUID> createdTransactions = new ArrayList<>();

	private final List<UUID> createdCustomers = new ArrayList<>();

	@AfterEach
	void deleteCommittedRows() {
		for (String code : createdCodes) {
			jdbc.sql("""
					DELETE FROM decision_rule_hit WHERE rule_version_id IN
					    (SELECT v.id FROM rule_version v JOIN rule r ON r.id = v.rule_id WHERE r.code = :code)
					""").param("code", code).update();
		}
		for (UUID transactionId : createdTransactions) {
			jdbc.sql("""
					DELETE FROM decision_rule_hit WHERE decision_id IN
					    (SELECT id FROM decision WHERE transaction_id = :id)
					""").param("id", transactionId).update();
			jdbc.sql("DELETE FROM decision WHERE transaction_id = :id").param("id", transactionId).update();
			jdbc.sql("DELETE FROM transaction WHERE id = :id").param("id", transactionId).update();
		}
		for (UUID customerId : createdCustomers) {
			jdbc.sql("DELETE FROM customer WHERE id = :id").param("id", customerId).update();
		}
		for (String code : createdCodes) {
			jdbc.sql("DELETE FROM rule_version WHERE rule_id IN (SELECT id FROM rule WHERE code = :code)")
				.param("code", code)
				.update();
			jdbc.sql("DELETE FROM rule WHERE code = :code").param("code", code).update();
		}
		cache.invalidate();
	}

	@Test
	void createsShadowsSubmitsAndApprovesWithTwoPeople() throws Exception {
		TestUser author = auth.createUser(RoleCode.RISK_LEAD);
		TestUser approver = auth.createUser(RoleCode.RISK_LEAD);
		TestUser analyst = auth.createUser(RoleCode.ANALYST);

		// AC 1: create, shadow and submit.
		MockHttpServletResponse created = createRule(author, "NIGHT_TRANSFER", NIGHT, "BLOCK");
		assertThat(created.getStatus()).isEqualTo(201);
		JsonNode detail = body(created);
		String ruleId = detail.get("id").asString();
		assertThat(detail.get("versions")).hasSize(1);
		JsonNode v1 = detail.get("versions").get(0);
		assertThat(v1.get("version").asInt()).isEqualTo(1);
		assertThat(v1.get("status").asString()).isEqualTo("DRAFT");
		assertThat(v1.get("createdBy").get("id").asString()).isEqualTo(author.id().toString());
		assertThat(v1.has("approvedBy") && v1.get("approvedBy").isNull()).isTrue();
		assertThat(v1.get("shadowStats").isNull()).isTrue();
		assertThat(detail.get("activeVersion").isNull()).isTrue();
		assertThat(detail.get("latestVersion").get("version").asInt()).isEqualTo(1);

		assertStatus(send(post(versionPath(ruleId, 1) + "/shadow"), author, null), 200, "SHADOW");

		MockHttpServletResponse early = send(post(versionPath(ruleId, 1) + "/submit"), author, null);
		assertProblem(early, 409);
		assertThat(body(early).get("detail").asString()).contains("shadow results");

		seedShadowRun(ruleId, 1);
		assertStatus(send(post(versionPath(ruleId, 1) + "/submit"), author, null), 200, "PENDING_APPROVAL");

		// AC 2: the creator and an analyst cannot approve; a second RISK_LEAD can.
		MockHttpServletResponse selfApproval = send(post(versionPath(ruleId, 1) + "/approve"), author, null);
		assertProblem(selfApproval, 403);
		assertThat(status(ruleId, 1)).isEqualTo("PENDING_APPROVAL");

		assertProblem(send(post(versionPath(ruleId, 1) + "/approve"), analyst, null), 403);
		assertThat(status(ruleId, 1)).isEqualTo("PENDING_APPROVAL");

		MockHttpServletResponse approved = send(post(versionPath(ruleId, 1) + "/approve"), approver, null);
		JsonNode approvedV1 = assertStatus(approved, 200, "ACTIVE");
		assertThat(approvedV1.get("approvedBy").get("id").asString()).isEqualTo(approver.id().toString());
		assertThat(approvedV1.get("approvedAt").isNull()).isFalse();

		// AC 3: the evaluator sees v1 without a restart or a manual invalidate.
		UUID v1Id = versionId(ruleId, 1);
		Evaluation afterV1 = evaluator.evaluate(vector(Map.of("is_night", true)), 0.1);
		assertThat(afterV1.hits()).filteredOn(hit -> hit.ruleVersionId().equals(v1Id))
			.singleElement()
			.satisfies(hit -> {
				assertThat(hit.matched()).isTrue();
				assertThat(hit.shadow()).isFalse();
			});
		assertThat(afterV1.verdict()).isEqualTo(Verdict.BLOCK);

		// AC 2: v2 replaces v1.
		MockHttpServletResponse newVersion = send(post("/api/v1/rules/" + ruleId + "/versions"), author,
				json.writeValueAsString(Map.of("condition", NIGHT, "action", "REVIEW")));
		JsonNode v2 = assertStatus(newVersion, 201, "DRAFT");
		assertThat(v2.get("version").asInt()).isEqualTo(2);
		assertStatus(send(post(versionPath(ruleId, 2) + "/shadow"), author, null), 200, "SHADOW");
		seedShadowRun(ruleId, 2);
		assertStatus(send(post(versionPath(ruleId, 2) + "/submit"), author, null), 200, "PENDING_APPROVAL");
		assertStatus(send(post(versionPath(ruleId, 2) + "/approve"), approver, null), 200, "ACTIVE");

		JsonNode after = body(send(get("/api/v1/rules/" + ruleId), analyst, null));
		List<Integer> order = new ArrayList<>();
		after.get("versions").forEach(version -> order.add(version.get("version").asInt()));
		assertThat(order).containsExactly(2, 1);
		assertThat(after.get("versions").get(0).get("status").asString()).isEqualTo("ACTIVE");
		assertThat(after.get("versions").get(1).get("status").asString()).isEqualTo("RETIRED");
		assertThat(after.get("versions").get(1).get("approvedBy").get("id").asString())
			.isEqualTo(approver.id().toString());
		assertThat(after.get("activeVersion").get("version").asInt()).isEqualTo(2);
		assertThat(after.get("latestVersion").get("version").asInt()).isEqualTo(2);
		assertThat(jdbc.sql("SELECT count(*) FROM rule_version WHERE rule_id = :id AND status = 'ACTIVE'")
			.param("id", UUID.fromString(ruleId))
			.query(Long.class)
			.single()).isEqualTo(1L);

		// AC 3: the evaluator now runs v2 and no longer v1.
		UUID v2Id = versionId(ruleId, 2);
		Evaluation afterV2 = evaluator.evaluate(vector(Map.of("is_night", true)), 0.1);
		assertThat(afterV2.hits()).extracting(RuleHitResult::ruleVersionId).contains(v2Id).doesNotContain(v1Id);

		// GET /rules lists it with its active and latest versions, ordered by code.
		JsonNode listed = body(send(get("/api/v1/rules"), analyst, null));
		List<String> codes = new ArrayList<>();
		listed.forEach(rule -> codes.add(rule.get("code").asString()));
		assertThat(codes).isSorted().contains("NIGHT_TRANSFER", "SCORE_BLOCK");
		for (JsonNode rule : listed) {
			if (rule.get("code").asString().equals("NIGHT_TRANSFER")) {
				assertThat(rule.get("activeVersion").get("version").asInt()).isEqualTo(2);
				assertThat(rule.get("latestVersion").get("version").asInt()).isEqualTo(2);
			}
		}
	}

	@Test
	void rejectsAndReportsErrors() throws Exception {
		TestUser author = auth.createUser(RoleCode.RISK_LEAD);
		TestUser approver = auth.createUser(RoleCode.RISK_LEAD);
		TestUser analyst = auth.createUser(RoleCode.ANALYST);
		String code = uniqueCode();
		String ruleId = body(createRule(author, code, NIGHT, "REVIEW")).get("id").asString();
		send(post(versionPath(ruleId, 1) + "/shadow"), author, null);
		seedShadowRun(ruleId, 1);
		send(post(versionPath(ruleId, 1) + "/submit"), author, null);

		// Reject, then a later submit clears the reason.
		MockHttpServletResponse rejected = send(post(versionPath(ruleId, 1) + "/reject"), approver,
				json.writeValueAsString(Map.of("reason", "Too broad")));
		JsonNode rejectedV1 = assertStatus(rejected, 200, "DRAFT");
		assertThat(rejectedV1.get("rejectionReason").asString()).isEqualTo("Too broad");
		assertStatus(send(post(versionPath(ruleId, 1) + "/shadow"), author, null), 200, "SHADOW");
		JsonNode resubmitted = assertStatus(send(post(versionPath(ruleId, 1) + "/submit"), author, null), 200,
				"PENDING_APPROVAL");
		assertThat(resubmitted.get("rejectionReason").isNull()).isTrue();

		assertThat(errorFields(send(post(versionPath(ruleId, 1) + "/reject"), approver,
				json.writeValueAsString(Map.of("reason", " "))))).contains("reason");

		// PATCH on an ACTIVE version is a conflict.
		send(post(versionPath(ruleId, 1) + "/approve"), approver, null);
		assertProblem(send(patch(versionPath(ruleId, 1)), author,
				json.writeValueAsString(Map.of("condition", NIGHT, "action", "BLOCK"))), 409);
		assertThat(status(ruleId, 1)).isEqualTo("ACTIVE");

		// Invalid condition, duplicate code, lowercase code, missing permission and unknown rule.
		Map<String, Object> badOp = Map.of("all", List.of(Map.of("feature", "is_night", "op", ">", "value", true)));
		assertThat(errorFields(createRule(author, uniqueCode(), badOp, "BLOCK"))).contains("condition.all[0].op");
		assertProblem(createRule(author, "SCORE_BLOCK", NIGHT, "BLOCK"), 409);
		assertThat(errorFields(createRule(author, "night_lower", NIGHT, "BLOCK"))).contains("code");
		assertProblem(createRule(analyst, uniqueCode(), NIGHT, "BLOCK"), 403);
		assertProblem(send(get("/api/v1/rules/" + UUID.randomUUID()), analyst, null), 404);
		assertProblem(send(get(versionPath(ruleId, 99)), analyst, null), 404);
	}

	@Test
	void theEditorOfADraftBecomesItsAuthorAndCannotApproveIt() throws Exception {
		TestUser author = auth.createUser(RoleCode.RISK_LEAD);
		TestUser editor = auth.createUser(RoleCode.RISK_LEAD);
		String ruleId = body(createRule(author, uniqueCode(), NIGHT, "REVIEW")).get("id").asString();

		JsonNode patched = assertStatus(send(patch(versionPath(ruleId, 1)), editor,
				json.writeValueAsString(Map.of("condition", NIGHT, "action", "BLOCK"))), 200, "DRAFT");
		assertThat(patched.get("createdBy").get("id").asString()).isEqualTo(editor.id().toString());
		assertThat(patched.get("action").asString()).isEqualTo("BLOCK");

		send(post(versionPath(ruleId, 1) + "/shadow"), editor, null);
		seedShadowRun(ruleId, 1);
		assertStatus(send(post(versionPath(ruleId, 1) + "/submit"), editor, null), 200, "PENDING_APPROVAL");

		assertProblem(send(post(versionPath(ruleId, 1) + "/approve"), editor, null), 403);
		assertThat(status(ruleId, 1)).isEqualTo("PENDING_APPROVAL");
		assertStatus(send(post(versionPath(ruleId, 1) + "/approve"), author, null), 200, "ACTIVE");
	}

	@Test
	void computesShadowStatistics() throws Exception {
		TestUser author = auth.createUser(RoleCode.RISK_LEAD);
		TestUser analyst = auth.createUser(RoleCode.ANALYST);
		String ruleId = body(createRule(author, uniqueCode(), NIGHT, "BLOCK")).get("id").asString();
		send(post(versionPath(ruleId, 1) + "/shadow"), author, null);
		UUID versionId = versionId(ruleId, 1);
		Instant earliest = Instant.now().minus(3, ChronoUnit.HOURS).truncatedTo(ChronoUnit.MILLIS);
		insertHit(versionId, "APPROVE", false, earliest.plus(30, ChronoUnit.MINUTES));
		insertHit(versionId, "APPROVE", true, earliest);
		insertHit(versionId, "REVIEW", true, earliest.plus(60, ChronoUnit.MINUTES));
		insertHit(versionId, "BLOCK", true, earliest.plus(90, ChronoUnit.MINUTES));

		JsonNode version = body(send(get(versionPath(ruleId, 1)), analyst, null));
		JsonNode stats = version.get("shadowStats");
		assertThat(stats.get("evaluated").asInt()).isEqualTo(4);
		assertThat(stats.get("matched").asInt()).isEqualTo(3);
		assertThat(stats.get("verdictChanges").asInt()).isEqualTo(2);
		assertThat(Instant.parse(stats.get("since").asString())).isEqualTo(earliest);
		assertThat(version.get("backtest").isNull()).isTrue();

		MockHttpServletResponse draft = send(post("/api/v1/rules/" + ruleId + "/versions"), author,
				json.writeValueAsString(Map.of("condition", NIGHT, "action", "BLOCK")));
		JsonNode draftBody = assertStatus(draft, 201, "DRAFT");
		assertThat(draftBody.get("shadowStats").isNull()).isTrue();
		assertThat(body(send(get(versionPath(ruleId, 2)), analyst, null)).get("shadowStats").isNull()).isTrue();
	}

	private MockHttpServletResponse createRule(TestUser caller, String code, Map<String, Object> condition,
			String action) throws Exception {
		if (!"SCORE_BLOCK".equals(code)) {
			createdCodes.add(code);
		}
		String body = json.writeValueAsString(
				Map.of("code", code, "name", "Rule " + code, "condition", condition, "action", action));
		return send(post("/api/v1/rules"), caller, body);
	}

	/** One shadow hit for the version plus a backtest, the two things submit requires. */
	private void seedShadowRun(String ruleId, int version) {
		insertHit(versionId(ruleId, version), "APPROVE", true, Instant.now());
		jdbc.sql("""
				UPDATE rule_version SET backtest_json = '{"casesEvaluated":0}'::jsonb
				WHERE rule_id = :ruleId AND version = :version
				""").param("ruleId", UUID.fromString(ruleId)).param("version", version).update();
	}

	private void insertHit(UUID versionId, String verdict, boolean matched, Instant decidedAt) {
		UUID customerId = jdbc.sql("""
				INSERT INTO customer (full_name, document_number, home_city, home_latitude, home_longitude)
				VALUES ('Rule Test', '000', 'Cali', 3.45, -76.53) RETURNING id
				""").query(UUID.class).single();
		createdCustomers.add(customerId);
		UUID transactionId = jdbc.sql("""
				INSERT INTO transaction (customer_id, type, amount, latitude, longitude, source, idempotency_key,
				                         occurred_at)
				VALUES (:customerId, 'DEBIT', 1000, 3.45, -76.53, 'SEED_DATASET', :key, :at) RETURNING id
				""")
			.param("customerId", customerId)
			.param("key", UUID.randomUUID().toString())
			.param("at", Timestamp.from(decidedAt))
			.query(UUID.class)
			.single();
		createdTransactions.add(transactionId);
		UUID decisionId = jdbc.sql("""
				INSERT INTO decision (transaction_id, kind, verdict, features_json, latency_ms, decided_at)
				VALUES (:transactionId, 'ORIGINAL', :verdict, '{}'::jsonb, 10, :at) RETURNING id
				""")
			.param("transactionId", transactionId)
			.param("verdict", verdict)
			.param("at", Timestamp.from(decidedAt))
			.query(UUID.class)
			.single();
		jdbc.sql("""
				INSERT INTO decision_rule_hit (decision_id, rule_version_id, matched, shadow)
				VALUES (:decisionId, :versionId, :matched, true)
				""").param("decisionId", decisionId).param("versionId", versionId).param("matched", matched).update();
	}

	private UUID versionId(String ruleId, int version) {
		return jdbc.sql("SELECT id FROM rule_version WHERE rule_id = :ruleId AND version = :version")
			.param("ruleId", UUID.fromString(ruleId))
			.param("version", version)
			.query(UUID.class)
			.single();
	}

	private String status(String ruleId, int version) {
		return jdbc.sql("SELECT status FROM rule_version WHERE rule_id = :ruleId AND version = :version")
			.param("ruleId", UUID.fromString(ruleId))
			.param("version", version)
			.query(String.class)
			.single();
	}

	private static String versionPath(String ruleId, int version) {
		return "/api/v1/rules/" + ruleId + "/versions/" + version;
	}

	private static String uniqueCode() {
		return "TEST_" + UUID.randomUUID().toString().replace("-", "").substring(0, 20).toUpperCase(Locale.ROOT);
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

	private JsonNode assertStatus(MockHttpServletResponse response, int httpStatus, String ruleStatus)
			throws Exception {
		assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(httpStatus);
		JsonNode version = body(response);
		assertThat(version.get("status").asString()).isEqualTo(ruleStatus);
		return version;
	}

	private void assertProblem(MockHttpServletResponse response, int status) throws Exception {
		assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(status);
		assertThat(response.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		assertThat(body(response).get("status").asInt()).isEqualTo(status);
	}

	/** Asserts a 400 problem+json and returns the fields of its {@code errors} array. */
	private List<String> errorFields(MockHttpServletResponse response) throws Exception {
		assertProblem(response, 400);
		List<String> fields = new ArrayList<>();
		body(response).get("errors").forEach(error -> fields.add(error.get("field").asString()));
		return fields;
	}

}
