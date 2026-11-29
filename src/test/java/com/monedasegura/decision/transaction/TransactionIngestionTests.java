package com.monedasegura.decision.transaction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.monedasegura.decision.TestcontainersConfiguration;
import com.monedasegura.decision.customer.Customer;
import com.monedasegura.decision.customer.CustomerRepository;
import com.monedasegura.decision.decision.DecisionCommittedEvent;
import com.monedasegura.decision.decision.TransactionCommittedEvent;
import com.monedasegura.decision.feature.FeatureCatalog;
import com.monedasegura.decision.rbac.PermissionCode;
import com.monedasegura.decision.rbac.RoleCode;
import com.monedasegura.decision.rbac.TestAuth;
import com.monedasegura.decision.rbac.UserResponse;
import com.monedasegura.decision.security.JwtTokenIssuer;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestComponent;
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
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, TestAuth.class, TransactionIngestionTests.EventRecorder.class })
class TransactionIngestionTests {

	private static final String FULL_NAME = "María Fernanda Gómez";

	private static final String DOCUMENT = "1144094821";

	private static final List<String> SEED_RULES = List.of("ATO_FAILED_LOGINS", "HIGH_AMOUNT_NEW_DEVICE",
			"SCORE_BLOCK", "SCORE_REVIEW", "VELOCITY_1H");

	private static final StubScoringService STUB = StubScoringService.start();

	private static volatile boolean warmedUp;

	@Autowired
	private MockMvc mvc;

	@Autowired
	private TestAuth auth;

	@Autowired
	private JwtTokenIssuer tokenIssuer;

	@Autowired
	private JsonMapper json;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private CustomerRepository customers;

	@Autowired
	private EventRecorder events;

	private String admin;

	@DynamicPropertySource
	static void scoring(DynamicPropertyRegistry registry) {
		registry.add("scoring.base-url", STUB::baseUrl);
		registry.add("scoring.score-timeout", () -> "5s");
		registry.add("scoring.connect-timeout", () -> "1s");
		// The breaker never opens here, so the 503s of one test do not degrade the next ones.
		registry.add("scoring.breaker.sliding-window-size", () -> "1000");
		registry.add("scoring.breaker.minimum-number-of-calls", () -> "1000");
	}

	@BeforeEach
	void setUp() throws Exception {
		jdbc.sql("""
				INSERT INTO model_version (version, trigger, algorithm, metrics_json, artifact_uri, artifact_sha256,
				    status, trained_at)
				VALUES ('v1', 'MANUAL', 'xgboost', '{}', 'test://models/v1', repeat('a', 64), 'ACTIVE', now())
				ON CONFLICT (artifact_uri) DO NOTHING""").update();
		admin = auth.createUser(RoleCode.ADMIN).authorization();
		STUB.answer(0.1, "v1");
		if (!warmedUp) {
			// The first request of a JVM loads Hibernate, Jackson and the HTTP client: keep it out of the latency checks.
			submit(newKey(), body(customer(), "fp-" + UUID.randomUUID(), "DEBIT", 10_000), admin);
			warmedUp = true;
		}
		events.clear();
	}

	@Test
	void blockPathStoresTheTransactionDecisionHitsAndCase() throws Exception {
		STUB.answer(0.95, "v1");
		String key = newKey();
		assertThat(key).hasSize(36);

		MockHttpServletResponse response = submit(key, body(customer(), "fp-" + UUID.randomUUID(), "TRANSFER", 250_000),
				admin);

		assertThat(response.getStatus()).isEqualTo(201);
		JsonNode result = json.readTree(response.getContentAsString());
		JsonNode decision = result.get("decision");
		assertThat(decision.get("verdict").asString()).isEqualTo("BLOCK");
		assertThat(decision.get("score").asDouble()).isEqualTo(0.95);
		assertThat(decision.get("modelVersion").asString()).isEqualTo("v1");
		assertThat(decision.get("degraded").asBoolean()).isFalse();
		assertThat(decision.get("kind").asString()).isEqualTo("ORIGINAL");
		assertThat(decision.get("caseId").isNull()).isFalse();
		assertThat(decision.get("latencyMs").asInt()).isLessThan(500);
		assertThat(decision.get("features").propertyNames()).containsExactlyInAnyOrderElementsOf(
				FeatureCatalog.vectorNames());
		JsonNode ruleHits = decision.get("ruleHits");
		assertThat(ruleHits.size()).isEqualTo(5);
		List<String> codes = new ArrayList<>();
		ruleHits.forEach(hit -> {
			assertThat(hit.propertyNames()).containsExactlyInAnyOrder("ruleId", "ruleCode", "version", "action",
					"matched", "shadow");
			codes.add(hit.get("ruleCode").asString());
		});
		assertThat(codes).containsExactlyInAnyOrderElementsOf(SEED_RULES);
		JsonNode transaction = result.get("transaction");
		assertThat(transaction.get("source").asString()).isEqualTo("SIMULATOR");
		assertThat(transaction.get("amount").isIntegralNumber()).isTrue();
		assertThat(transaction.get("amount").asLong()).isEqualTo(250_000);

		assertThat(count("SELECT count(*) FROM transaction WHERE idempotency_key = ?", key)).isEqualTo(1);
		assertThat(count(decisionsSql(), key)).isEqualTo(1);
		assertThat(count("SELECT count(*) FROM decision d JOIN transaction t ON t.id = d.transaction_id "
				+ "WHERE t.idempotency_key = ? AND (SELECT count(*) FROM jsonb_object_keys(d.features_json)) = 19 "
				+ "AND d.latency_ms < 500", key)).isEqualTo(1);
		assertThat(count(hitsSql(), key)).isEqualTo(5);
		assertThat(count(casesSql() + " AND c.status = 'OPEN' AND c.assigned_to_id IS NULL", key)).isEqualTo(1);
	}

	@Test
	void replayReturnsTheStoredResultAndADifferentBodyIs422() throws Exception {
		STUB.answer(0.95, "v1");
		String key = newKey();
		Map<String, Object> body = body(customer(), "fp-" + UUID.randomUUID(), "TRANSFER", 250_000);
		MockHttpServletResponse first = submit(key, body, admin);
		assertThat(first.getStatus()).isEqualTo(201);
		events.clear();

		MockHttpServletResponse replay = submit(key, body, admin);

		assertThat(replay.getStatus()).isEqualTo(200);
		JsonNode firstBody = json.readTree(first.getContentAsString());
		assertThat(json.readTree(replay.getContentAsString())).isEqualTo(firstBody);
		assertCounts(key, 1, 1, 5, 1);

		Map<String, Object> changed = new LinkedHashMap<>(body);
		changed.put("amount", 260_000);
		MockHttpServletResponse reused = submit(key, changed, admin);

		assertThat(reused.getStatus()).isEqualTo(422);
		assertThat(reused.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		assertCounts(key, 1, 1, 5, 1);
		assertThat(count("SELECT count(*) FROM transaction WHERE idempotency_key = ? AND amount = 250000", key))
			.isEqualTo(1);
		assertThat(events.transactions()).isEmpty();
		assertThat(events.decisions()).isEmpty();
	}

	@Test
	void unavailableScoringDecidesWithRulesOnly() throws Exception {
		STUB.unavailable();
		String key = newKey();

		MockHttpServletResponse response = submit(key, body(customer(), "fp-" + UUID.randomUUID(), "DEBIT", 50_000),
				admin);

		assertThat(response.getStatus()).isEqualTo(201);
		JsonNode decision = json.readTree(response.getContentAsString()).get("decision");
		assertThat(decision.get("degraded").asBoolean()).isTrue();
		assertThat(decision.get("score").isNull()).isTrue();
		assertThat(decision.get("modelVersion").isNull()).isTrue();
		assertThat(decision.get("verdict").asString()).isEqualTo("APPROVE");
		assertThat(decision.get("caseId").isNull()).isTrue();
		assertThat(count(decisionsSql() + " AND d.model_version_id IS NULL", key)).isEqualTo(1);
	}

	@Test
	void balanceQueryIsStoredButNotDecided() throws Exception {
		String key = newKey();

		MockHttpServletResponse response = submit(key,
				body(customer(), "fp-" + UUID.randomUUID(), "BALANCE_QUERY", 0), admin);

		assertThat(response.getStatus()).isEqualTo(201);
		JsonNode result = json.readTree(response.getContentAsString());
		assertThat(result.has("decision")).isTrue();
		assertThat(result.get("decision").isNull()).isTrue();
		assertThat(count("SELECT count(*) FROM transaction WHERE idempotency_key = ?", key)).isEqualTo(1);
		assertThat(count(decisionsSql(), key)).isZero();
	}

	@Test
	void unknownCustomerIs404AndStoresNothing() throws Exception {
		String key = newKey();

		MockHttpServletResponse response = submit(key, body(UUID.randomUUID(), "fp-" + UUID.randomUUID(), "DEBIT",
				50_000), admin);

		assertThat(response.getStatus()).isEqualTo(404);
		assertThat(response.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		assertThat(count("SELECT count(*) FROM transaction WHERE idempotency_key = ?", key)).isZero();
	}

	@Test
	void missingOrShortIdempotencyKeyIs400() throws Exception {
		Map<String, Object> body = body(customer(), "fp-" + UUID.randomUUID(), "DEBIT", 50_000);

		MockHttpServletResponse missing = submit(null, body, admin);
		MockHttpServletResponse shortKey = submit("1234567", body, admin);

		assertThat(missing.getStatus()).isEqualTo(400);
		assertThat(missing.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		assertThat(shortKey.getStatus()).isEqualTo(400);
		assertThat(shortKey.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		assertThat(count("SELECT count(*) FROM transaction WHERE idempotency_key = ?", "1234567")).isZero();
	}

	@Test
	void invalidBodyIs400() throws Exception {
		Map<String, Object> body = body(customer(), "fp-" + UUID.randomUUID(), "DEBIT", 50_000);
		body.put("latitude", 91);
		body.put("currency", "USD");

		MockHttpServletResponse response = submit(newKey(), body, admin);

		assertThat(response.getStatus()).isEqualTo(400);
		assertThat(response.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
	}

	@Test
	void anUnseenFingerprintRegistersOneDevice() throws Exception {
		UUID customerId = customer();
		String fingerprint = "fp-" + UUID.randomUUID();
		Instant occurredAt = Instant.parse("2026-11-20T15:00:00Z");
		Map<String, Object> first = body(customerId, fingerprint, "DEBIT", 50_000);
		first.put("deviceOs", "ANDROID");
		first.put("occurredAt", occurredAt.toString());

		MockHttpServletResponse firstResponse = submit(newKey(), first, admin);

		assertThat(firstResponse.getStatus()).isEqualTo(201);
		assertThat(json.readTree(firstResponse.getContentAsString())
			.at("/decision/features/is_new_device")
			.asBoolean()).isTrue();
		Map<String, Object> device = jdbc.sql("SELECT os, first_seen_at FROM device WHERE fingerprint = ?")
			.param(fingerprint)
			.query()
			.singleRow();
		assertThat(device.get("os")).isEqualTo("ANDROID");
		assertThat(((Timestamp) device.get("first_seen_at")).toInstant()).isEqualTo(occurredAt);

		Map<String, Object> second = body(customerId, fingerprint, "DEBIT", 50_000);
		second.put("deviceOs", "ANDROID");
		second.put("occurredAt", occurredAt.plusSeconds(600).toString());
		MockHttpServletResponse secondResponse = submit(newKey(), second, admin);

		assertThat(secondResponse.getStatus()).isEqualTo(201);
		assertThat(json.readTree(secondResponse.getContentAsString())
			.at("/decision/features/is_new_device")
			.asBoolean()).isFalse();
		assertThat(count("SELECT count(*) FROM device WHERE fingerprint = ?", fingerprint)).isEqualTo(1);
	}

	@Test
	void detailMasksTheCustomerAndShowsTheScenarioOnlyWithDashboardRead() throws Exception {
		STUB.answer(0.95, "v1");
		JsonNode submitted = json.readTree(
				submit(newKey(), body(customer(), "fp-" + UUID.randomUUID(), "TRANSFER", 250_000), admin)
					.getContentAsString());
		String transactionId = submitted.at("/transaction/id").asString();

		MockHttpServletResponse response = detail(transactionId, admin);

		assertThat(response.getStatus()).isEqualTo(200);
		String raw = response.getContentAsString();
		JsonNode detail = json.readTree(raw);
		assertThat(detail.at("/customer/maskedName").asString()).isEqualTo("María F*** G***");
		assertThat(detail.at("/customer/maskedDocument").asString()).isEqualTo("****4821");
		assertThat(detail.get("customer").propertyNames()).containsExactlyInAnyOrder("id", "maskedName",
				"maskedDocument", "homeCity", "createdAt");
		assertThat(raw).doesNotContain("fullName", "documentNumber", FULL_NAME, DOCUMENT, "Fernanda", "Gómez");
		assertThat(detail.get("decisions").size()).isEqualTo(1);
		assertThat(detail.at("/decisions/0/kind").asString()).isEqualTo("ORIGINAL");
		assertThat(detail.at("/decisions/0/id")).isEqualTo(submitted.at("/decision/id"));
		assertThat(detail.at("/transaction/scenario").asString()).isEqualTo("NORMAL");

		String caseReader = "Bearer " + tokenIssuer.issue(new UserResponse(UUID.randomUUID(), "Case Reader",
				"case-reader@example.co", true, List.of(), List.of(PermissionCode.CASE_READ))).value();
		MockHttpServletResponse withoutDashboard = detail(transactionId, caseReader);

		assertThat(withoutDashboard.getStatus()).isEqualTo(200);
		assertThat(json.readTree(withoutDashboard.getContentAsString()).get("transaction").has("scenario")).isFalse();
	}

	@Test
	void detailOfAnUnknownTransactionIs404() throws Exception {
		MockHttpServletResponse response = detail(UUID.randomUUID().toString(), admin);

		assertThat(response.getStatus()).isEqualTo(404);
		assertThat(response.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
	}

	@Test
	void detailWithoutCaseReadIs403() throws Exception {
		JsonNode submitted = json.readTree(
				submit(newKey(), body(customer(), "fp-" + UUID.randomUUID(), "DEBIT", 50_000), admin)
					.getContentAsString());

		MockHttpServletResponse response = detail(submitted.at("/transaction/id").asString(),
				auth.createUser().authorization());

		assertThat(response.getStatus()).isEqualTo(403);
		assertThat(response.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
	}

	@Test
	void submitWithoutSimulatorRunIs403AndStoresNothing() throws Exception {
		String key = newKey();

		MockHttpServletResponse response = submit(key, body(customer(), "fp-" + UUID.randomUUID(), "DEBIT", 50_000),
				auth.createUser(RoleCode.ANALYST).authorization());

		assertThat(response.getStatus()).isEqualTo(403);
		assertThat(response.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		assertThat(count("SELECT count(*) FROM transaction WHERE idempotency_key = ?", key)).isZero();
	}

	@Test
	void eventsArePublishedAfterCommitOnlyForStoredRows() throws Exception {
		UUID customerId = customer();
		String fingerprint = "fp-" + UUID.randomUUID();
		String key = newKey();
		Map<String, Object> body = body(customerId, fingerprint, "DEBIT", 50_000);

		JsonNode decided = json.readTree(submit(key, body, admin).getContentAsString());

		assertThat(events.transactions()).extracting(TransactionCommittedEvent::transactionId)
			.containsExactly(UUID.fromString(decided.at("/transaction/id").asString()));
		assertThat(events.decisions()).extracting(DecisionCommittedEvent::decisionId)
			.containsExactly(UUID.fromString(decided.at("/decision/id").asString()));

		JsonNode balance = json.readTree(
				submit(newKey(), body(customerId, fingerprint, "BALANCE_QUERY", 0), admin).getContentAsString());

		assertThat(events.transactions()).hasSize(2);
		assertThat(events.transactions().get(1).transactionId())
			.isEqualTo(UUID.fromString(balance.at("/transaction/id").asString()));
		assertThat(events.decisions()).hasSize(1);

		assertThat(submit(key, body, admin).getStatus()).isEqualTo(200);
		Map<String, Object> changed = new LinkedHashMap<>(body);
		changed.put("amount", 60_000);
		assertThat(submit(key, changed, admin).getStatus()).isEqualTo(422);

		assertThat(events.transactions()).hasSize(2);
		assertThat(events.decisions()).hasSize(1);
	}

	private void assertCounts(String key, int transactions, int decisions, int hits, int cases) {
		assertThat(count("SELECT count(*) FROM transaction WHERE idempotency_key = ?", key)).isEqualTo(transactions);
		assertThat(count(decisionsSql(), key)).isEqualTo(decisions);
		assertThat(count(hitsSql(), key)).isEqualTo(hits);
		assertThat(count(casesSql(), key)).isEqualTo(cases);
	}

	private static String decisionsSql() {
		return "SELECT count(*) FROM decision d JOIN transaction t ON t.id = d.transaction_id "
				+ "WHERE t.idempotency_key = ?";
	}

	private static String hitsSql() {
		return "SELECT count(*) FROM decision_rule_hit h JOIN decision d ON d.id = h.decision_id "
				+ "JOIN transaction t ON t.id = d.transaction_id WHERE t.idempotency_key = ?";
	}

	private static String casesSql() {
		return "SELECT count(*) FROM fraud_case c JOIN decision d ON d.id = c.decision_id "
				+ "JOIN transaction t ON t.id = d.transaction_id WHERE t.idempotency_key = ?";
	}

	private long count(String sql, String key) {
		return jdbc.sql(sql).param(key).query(Long.class).single();
	}

	private UUID customer() {
		Customer customer = new Customer();
		customer.setFullName(FULL_NAME);
		customer.setDocumentNumber(DOCUMENT);
		customer.setCountry("CO");
		customer.setHomeCity("Cali");
		customer.setHomeLatitude(3.4516);
		customer.setHomeLongitude(-76.5320);
		customers.save(customer);
		// An account well past its first days, so the seed rules see an established customer.
		jdbc.sql("UPDATE customer SET created_at = ? WHERE id = ?")
			.param(Instant.parse("2025-01-01T00:00:00Z").atOffset(ZoneOffset.UTC))
			.param(customer.getId())
			.update();
		return customer.getId();
	}

	private static Map<String, Object> body(UUID customerId, String fingerprint, String type, long amount) {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("customerId", customerId.toString());
		body.put("deviceFingerprint", fingerprint);
		body.put("type", type);
		body.put("category", "shopping_net");
		body.put("amount", amount);
		body.put("latitude", 3.4516);
		body.put("longitude", -76.5320);
		body.put("counterparty", "ACC-123456");
		return body;
	}

	private static String newKey() {
		return UUID.randomUUID().toString();
	}

	private MockHttpServletResponse submit(String key, Map<String, Object> body, String authorization)
			throws Exception {
		MockHttpServletRequestBuilder request = post("/api/v1/transactions").contextPath("/api/v1")
			.header(HttpHeaders.AUTHORIZATION, authorization)
			.contentType(MediaType.APPLICATION_JSON)
			.content(json.writeValueAsString(body));
		if (key != null) {
			request.header("Idempotency-Key", key);
		}
		return mvc.perform(request).andReturn().getResponse();
	}

	private MockHttpServletResponse detail(String transactionId, String authorization) throws Exception {
		return mvc
			.perform(get("/api/v1/transactions/" + transactionId).contextPath("/api/v1")
				.header(HttpHeaders.AUTHORIZATION, authorization))
			.andReturn()
			.getResponse();
	}

	/** Records the committed events, as a post-commit listener would see them. */
	@TestComponent
	static class EventRecorder {

		private final List<TransactionCommittedEvent> transactions = new CopyOnWriteArrayList<>();

		private final List<DecisionCommittedEvent> decisions = new CopyOnWriteArrayList<>();

		@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
		void onTransaction(TransactionCommittedEvent event) {
			transactions.add(event);
		}

		@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
		void onDecision(DecisionCommittedEvent event) {
			decisions.add(event);
		}

		List<TransactionCommittedEvent> transactions() {
			return transactions;
		}

		List<DecisionCommittedEvent> decisions() {
			return decisions;
		}

		void clear() {
			transactions.clear();
			decisions.clear();
		}

	}

	/** A scoring-service on an ephemeral port that answers a fixed score, or 503 (no model). */
	static final class StubScoringService {

		private final HttpServer server;

		private volatile String answer;

		private StubScoringService(HttpServer server) {
			this.server = server;
		}

		static StubScoringService start() {
			try {
				HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
				StubScoringService stub = new StubScoringService(server);
				server.setExecutor(Executors.newCachedThreadPool());
				server.createContext("/", stub::handle);
				server.start();
				return stub;
			}
			catch (IOException ex) {
				throw new UncheckedIOException(ex);
			}
		}

		String baseUrl() {
			return "http://127.0.0.1:" + server.getAddress().getPort();
		}

		void answer(double score, String modelVersion) {
			answer = "{\"score\":" + score + ",\"modelVersion\":\"" + modelVersion + "\",\"latencyMs\":3";
		}

		void unavailable() {
			answer = null;
		}

		private void handle(HttpExchange exchange) throws IOException {
			String request = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
			String current = answer;
			try {
				if (current == null) {
					send(exchange, 503, "application/problem+json", "{\"title\":\"No model loaded\",\"status\":503}");
				}
				else {
					String transactionId = JsonMapper.builder().build().readTree(request).get("transactionId").asString();
					send(exchange, 200, "application/json",
							current + ",\"transactionId\":\"" + transactionId + "\"}");
				}
			}
			finally {
				exchange.close();
			}
		}

		private static void send(HttpExchange exchange, int status, String contentType, String body)
				throws IOException {
			byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders().set("Content-Type", contentType);
			exchange.sendResponseHeaders(status, bytes.length);
			exchange.getResponseBody().write(bytes);
		}

	}

}
