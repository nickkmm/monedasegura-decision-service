package com.monedasegura.decision.rule;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.monedasegura.decision.TestcontainersConfiguration;
import com.monedasegura.decision.rbac.RoleCode;
import com.monedasegura.decision.rbac.TestAuth;
import com.monedasegura.decision.rbac.TestAuth.TestUser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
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
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * A rule version taken through the API changes what {@code POST /transactions} decides, with no restart and no
 * manual cache invalidation: first as a shadow hit, then as an active rule.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, TestAuth.class })
class RuleActivationEndToEndTests {

	private static final HttpServer SCORING = startScoringStub();

	// Matches every transaction of this test and none of the seed rules does at score 0.1.
	private static final Map<String, Object> ANY_AMOUNT = Map.of("all",
			List.of(Map.of("feature", "amount", "op", ">=", "value", 1)));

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

	private String code;

	@DynamicPropertySource
	static void scoring(DynamicPropertyRegistry registry) {
		registry.add("scoring.base-url", () -> "http://127.0.0.1:" + SCORING.getAddress().getPort());
		registry.add("scoring.score-timeout", () -> "5s");
		registry.add("scoring.connect-timeout", () -> "1s");
	}

	@AfterEach
	void deleteTheRule() {
		jdbc.sql("""
				DELETE FROM decision_rule_hit WHERE rule_version_id IN
				    (SELECT v.id FROM rule_version v JOIN rule r ON r.id = v.rule_id WHERE r.code = :code)
				""").param("code", code).update();
		jdbc.sql("DELETE FROM rule_version WHERE rule_id IN (SELECT id FROM rule WHERE code = :code)")
			.param("code", code)
			.update();
		jdbc.sql("DELETE FROM rule WHERE code = :code").param("code", code).update();
		cache.invalidate();
	}

	@Test
	void anApprovedVersionDecidesTheNextTransactionWithoutARestart() throws Exception {
		TestUser author = auth.createUser(RoleCode.RISK_LEAD);
		TestUser approver = auth.createUser(RoleCode.RISK_LEAD);
		TestUser simulator = auth.createUser(RoleCode.ADMIN);
		UUID customerId = customer();
		code = "E2E_" + UUID.randomUUID().toString().replace("-", "").substring(0, 20).toUpperCase(Locale.ROOT);

		MockHttpServletResponse created = send(post("/api/v1/rules"), author, json.writeValueAsString(
				Map.of("code", code, "name", "Any amount", "condition", ANY_AMOUNT, "action", "REVIEW")));
		assertThat(created.getStatus()).as(created.getContentAsString()).isEqualTo(201);
		String ruleId = json.readTree(created.getContentAsString()).get("id").asString();
		String v1 = "/api/v1/rules/" + ruleId + "/versions/1";
		assertThat(send(post(v1 + "/shadow"), author, null).getStatus()).isEqualTo(200);

		// In shadow, the pipeline records a matched shadow hit that does not change the verdict.
		JsonNode shadowed = decide(simulator, customerId);
		assertThat(shadowed.get("verdict").asString()).isEqualTo("APPROVE");
		assertThat(hit(shadowed).get("matched").asBoolean()).isTrue();
		assertThat(hit(shadowed).get("shadow").asBoolean()).isTrue();

		// The shadow hit written by POST /transactions is what submit requires; the backtest is out of scope.
		jdbc.sql("UPDATE rule_version SET backtest_json = '{\"casesEvaluated\":0}'::jsonb "
				+ "WHERE rule_id = :ruleId AND version = 1")
			.param("ruleId", UUID.fromString(ruleId))
			.update();
		assertThat(send(post(v1 + "/submit"), author, null).getStatus()).isEqualTo(200);
		assertThat(send(post(v1 + "/approve"), approver, null).getStatus()).isEqualTo(200);

		JsonNode active = decide(simulator, customerId);
		assertThat(active.get("verdict").asString()).isEqualTo("REVIEW");
		assertThat(hit(active).get("matched").asBoolean()).isTrue();
		assertThat(hit(active).get("shadow").asBoolean()).isFalse();
		assertThat(active.get("caseId").isNull()).isFalse();
	}

	private JsonNode decide(TestUser caller, UUID customerId) throws Exception {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("customerId", customerId.toString());
		body.put("deviceFingerprint", "fp-" + UUID.randomUUID());
		body.put("type", "DEBIT");
		body.put("category", "grocery_pos");
		body.put("amount", 10_000);
		body.put("latitude", 3.4516);
		body.put("longitude", -76.5320);
		MockHttpServletRequestBuilder request = post("/api/v1/transactions").header("Idempotency-Key",
				UUID.randomUUID().toString());
		MockHttpServletResponse response = send(request, caller, json.writeValueAsString(body));
		assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(201);
		JsonNode decision = json.readTree(response.getContentAsString()).get("decision");
		assertThat(decision.get("degraded").asBoolean()).isFalse();
		return decision;
	}

	private JsonNode hit(JsonNode decision) {
		for (JsonNode hit : decision.get("ruleHits")) {
			if (hit.get("ruleCode").asString().equals(code)) {
				return hit;
			}
		}
		throw new AssertionError("No hit for " + code + " in " + decision);
	}

	private UUID customer() {
		return jdbc.sql("""
				INSERT INTO customer (full_name, document_number, home_city, home_latitude, home_longitude, created_at)
				VALUES ('Rule E2E', '000', 'Cali', 3.4516, -76.5320, now() - interval '1 year') RETURNING id
				""").query(UUID.class).single();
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

	/** A scoring-service on an ephemeral port that always answers a low score. */
	private static HttpServer startScoringStub() {
		try {
			HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
			server.createContext("/", RuleActivationEndToEndTests::score);
			server.start();
			return server;
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
	}

	private static void score(HttpExchange exchange) throws IOException {
		try {
			String request = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
			String transactionId = JsonMapper.builder().build().readTree(request).get("transactionId").asString();
			byte[] bytes = ("{\"score\":0.1,\"modelVersion\":\"v1\",\"latencyMs\":3,\"transactionId\":\""
					+ transactionId + "\"}")
				.getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders().set("Content-Type", "application/json");
			exchange.sendResponseHeaders(200, bytes.length);
			exchange.getResponseBody().write(bytes);
		}
		finally {
			exchange.close();
		}
	}

}
