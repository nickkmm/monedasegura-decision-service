package com.monedasegura.decision.decision;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.monedasegura.decision.TestcontainersConfiguration;
import com.monedasegura.decision.rbac.RoleCode;
import com.monedasegura.decision.rbac.TestAuth;
import com.monedasegura.decision.scoring.ScoringHealth;
import com.monedasegura.decision.scoring.ScoringStub;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.AfterAll;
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
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.MessageListenerContainer;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.kafka.KafkaContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * A degraded ORIGINAL decision gets one REEVALUATION once scoring is back, through the Kafka listener or the
 * sweeper. The listener is off in tests: the tests that need it start it, and {@link #stopTheListener()} stops it.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, TestAuth.class })
class ReevaluationTests {

	private static final ScoringStub SCORING = new ScoringStub().start();

	@Autowired
	private MockMvc mvc;

	@Autowired
	private TestAuth auth;

	@Autowired
	private JsonMapper json;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private KafkaContainer kafka;

	@Autowired
	private KafkaTemplate<String, DecisionEvent> kafkaTemplate;

	@Autowired
	private KafkaListenerEndpointRegistry listeners;

	@Autowired
	private ReevaluationService reevaluation;

	@Autowired
	private DegradedDecisionSweeper sweeper;

	@Autowired
	private ScoringHealth scoringHealth;

	private String admin;

	@DynamicPropertySource
	static void scoring(DynamicPropertyRegistry registry) {
		registry.add("scoring.base-url", SCORING::baseUrl);
		registry.add("scoring.score-timeout", () -> "5s");
		registry.add("scoring.connect-timeout", () -> "1s");
		// The breaker never opens here, so the 503s of one test do not degrade the next ones.
		registry.add("scoring.breaker.sliding-window-size", () -> "1000");
		registry.add("scoring.breaker.minimum-number-of-calls", () -> "1000");
	}

	@AfterAll
	static void stopScoring() {
		SCORING.stop();
	}

	@BeforeEach
	void setUp() {
		jdbc.sql("""
				INSERT INTO model_version (version, trigger, algorithm, metrics_json, artifact_uri, artifact_sha256,
				    status, trained_at)
				VALUES ('v1', 'MANUAL', 'xgboost', '{}', 'test://models/v1', repeat('a', 64), 'ACTIVE', now())
				ON CONFLICT (artifact_uri) DO NOTHING""").update();
		admin = auth.createUser(RoleCode.ADMIN).authorization();
		scoringHealth.record(null, null, null);
		scoringDown();
	}

	@AfterEach
	void stopTheListener() {
		listener().stop();
	}

	@Test
	void theListenerReevaluatesADegradedApproveAsABlock() throws Exception {
		JsonNode original = submit(10_000);
		assertThat(original.get("degraded").asBoolean()).isTrue();
		assertThat(original.get("verdict").asString()).isEqualTo("APPROVE");
		assertThat(original.get("score").isNull()).isTrue();
		String transactionId = original.get("transactionId").asString();
		JsonNode storedOriginal = decisions(transactionId).get(0);

		scoringUp();
		listener().start();

		assertThat(DecisionTopic.await(() -> reevaluations(transactionId) == 1)).isTrue();
		JsonNode decisions = decisions(transactionId);
		assertThat(decisions).hasSize(2);
		assertThat(decisions.get(0)).isEqualTo(storedOriginal);
		JsonNode reevaluated = decisions.get(1);
		assertThat(reevaluated.get("kind").asString()).isEqualTo("REEVALUATION");
		assertThat(reevaluated.get("features")).isEqualTo(storedOriginal.get("features"));
		assertThat(reevaluated.get("score").asDouble()).isEqualTo(0.95);
		assertThat(reevaluated.get("modelVersion").asString()).isEqualTo("v1");
		assertThat(reevaluated.get("degraded").asBoolean()).isFalse();
		assertThat(reevaluated.get("verdict").asString()).isEqualTo("BLOCK");
		assertThat(reevaluated.get("caseId").isNull()).isFalse();

		// The REEVALUATION is published too, after the ORIGINAL.
		List<ConsumerRecord<String, String>> records = DecisionTopic.records(kafka.getBootstrapServers(),
				transactionId, 2);
		assertThat(records).extracting(record -> json.readTree(record.value()).get("kind").asString())
			.containsExactly("ORIGINAL", "REEVALUATION");
	}

	@Test
	void callingReevaluateTwiceOrConcurrentlyStoresOneReevaluation() throws Exception {
		JsonNode first = submit(10_000);
		JsonNode second = submit(10_000);
		scoringUp();

		reevaluation.reevaluate(id(first));
		reevaluation.reevaluate(id(first));

		CountDownLatch go = new CountDownLatch(1);
		List<CompletableFuture<Void>> racers = List.of(race(go, id(second)), race(go, id(second)),
				race(go, id(second)));
		go.countDown();
		CompletableFuture.allOf(racers.toArray(CompletableFuture[]::new)).join();

		assertThat(reevaluations(first.get("transactionId").asString())).isEqualTo(1);
		assertThat(reevaluations(second.get("transactionId").asString())).isEqualTo(1);
	}

	@Test
	void aRedeliveredEventStoresOneReevaluation() throws Exception {
		JsonNode original = submit(10_000);
		String transactionId = original.get("transactionId").asString();
		scoringUp();
		DecisionEvent event = new DecisionEvent(id(original), UUID.fromString(transactionId), DecisionKind.ORIGINAL,
				Verdict.APPROVE, null, true, null, Instant.parse(original.get("decidedAt").asString()));
		// With the one published after the commit, the listener gets the same event three times.
		kafkaTemplate.send(DecisionPublisher.TOPIC, transactionId, event).get();
		kafkaTemplate.send(DecisionPublisher.TOPIC, transactionId, event).get();

		listener().start();

		assertThat(DecisionTopic.await(() -> reevaluations(transactionId) == 1
				&& DecisionTopic.consumed(kafka.getBootstrapServers(), "decision-service-reevaluator")))
			.isTrue();
		assertThat(reevaluations(transactionId)).isEqualTo(1);
	}

	@Test
	void aDecisionThatIsNotDegradedIsNotReevaluated() throws Exception {
		scoringUp();
		JsonNode original = submit(10_000);
		assertThat(original.get("degraded").asBoolean()).isFalse();
		int scoreCalls = SCORING.requests("POST", "/score").size();

		reevaluation.reevaluate(id(original));

		assertThat(SCORING.requests("POST", "/score")).hasSize(scoreCalls);
		assertThat(reevaluations(original.get("transactionId").asString())).isZero();
	}

	@Test
	void whileScoringIsDownNothingIsStoredAndTheOriginalIsUnchanged() throws Exception {
		JsonNode original = submit(10_000);
		Map<String, Object> before = row(id(original));
		int scoreCalls = SCORING.requests("POST", "/score").size();

		reevaluation.reevaluate(id(original));

		assertThat(SCORING.requests("POST", "/score")).hasSize(scoreCalls + 1);
		assertThat(reevaluations(original.get("transactionId").asString())).isZero();
		assertThat(row(id(original))).isEqualTo(before);
	}

	@Test
	void aTransactionWithACaseDoesNotGetASecondOne() throws Exception {
		// HIGH_AMOUNT_NEW_DEVICE matches without a score: the degraded original is a REVIEW with a case.
		JsonNode original = submit(3_000_000);
		assertThat(original.get("degraded").asBoolean()).isTrue();
		assertThat(original.get("verdict").asString()).isEqualTo("REVIEW");
		assertThat(original.get("caseId").isNull()).isFalse();
		String transactionId = original.get("transactionId").asString();
		scoringUp();

		reevaluation.reevaluate(id(original));

		JsonNode decisions = decisions(transactionId);
		assertThat(decisions).hasSize(2);
		assertThat(decisions.get(0).get("caseId")).isEqualTo(original.get("caseId"));
		assertThat(decisions.get(1).get("kind").asString()).isEqualTo("REEVALUATION");
		assertThat(decisions.get(1).get("verdict").asString()).isEqualTo("BLOCK");
		assertThat(decisions.get(1).get("caseId").isNull()).isTrue();
		assertThat(jdbc.sql("""
				SELECT count(*) FROM fraud_case c JOIN decision d ON d.id = c.decision_id
				WHERE d.transaction_id = :transactionId""")
			.param("transactionId", UUID.fromString(transactionId))
			.query(Integer.class)
			.single()).isEqualTo(1);
	}

	@Test
	void theSweeperWaitsForAHealthyScoringServiceWithAModel() throws Exception {
		// The listener is stopped: this decision's event is never consumed.
		JsonNode original = submit(10_000);
		String transactionId = original.get("transactionId").asString();
		scoringUp();
		int scoreCalls = SCORING.requests("POST", "/score").size();

		sweeper.sweep();
		scoringHealth.record("DEGRADED", "v1", Instant.now());
		sweeper.sweep();
		scoringHealth.record("UP", null, Instant.now());
		sweeper.sweep();
		scoringHealth.record(ScoringHealth.UNREACHABLE, null, Instant.now());
		sweeper.sweep();

		assertThat(SCORING.requests("POST", "/score")).hasSize(scoreCalls);
		assertThat(reevaluations(transactionId)).isZero();

		scoringHealth.record("UP", "v1", Instant.now());
		sweeper.sweep();

		assertThat(reevaluations(transactionId)).isEqualTo(1);
		assertThat(decisions(transactionId).get(1).get("verdict").asString()).isEqualTo("BLOCK");
	}

	private CompletableFuture<Void> race(CountDownLatch go, UUID decisionId) {
		return CompletableFuture.runAsync(() -> {
			try {
				go.await();
			}
			catch (InterruptedException ex) {
				Thread.currentThread().interrupt();
				return;
			}
			reevaluation.reevaluate(decisionId);
		});
	}

	private MessageListenerContainer listener() {
		return listeners.getListenerContainer(ReevaluationListener.ID);
	}

	private static void scoringDown() {
		SCORING.answer("POST", "/score", 503,
				"{\"title\":\"No active model\",\"status\":503,\"reason\":\"NO_ACTIVE_MODEL\"}");
	}

	private static void scoringUp() {
		SCORING.answer("POST", "/score", 200, "{\"score\":0.95,\"modelVersion\":\"v1\",\"latencyMs\":3}");
	}

	private int reevaluations(String transactionId) {
		return jdbc.sql("SELECT count(*) FROM decision WHERE transaction_id = :transactionId AND kind = 'REEVALUATION'")
			.param("transactionId", UUID.fromString(transactionId))
			.query(Integer.class)
			.single();
	}

	private Map<String, Object> row(UUID decisionId) {
		return jdbc.sql("""
				SELECT kind, verdict, score, degraded, features_json::text AS features, latency_ms, decided_at,
				    model_version_id
				FROM decision WHERE id = :id""").param("id", decisionId).query().singleRow();
	}

	private static UUID id(JsonNode decision) {
		return UUID.fromString(decision.get("id").asString());
	}

	private JsonNode decisions(String transactionId) throws Exception {
		MockHttpServletResponse response = mvc
			.perform(get("/api/v1/transactions/" + transactionId).contextPath("/api/v1")
				.header(HttpHeaders.AUTHORIZATION, admin))
			.andReturn()
			.getResponse();
		assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
		return json.readTree(response.getContentAsString()).get("decisions");
	}

	/** Submits a DEBIT of {@code amount} from a new device and returns the decision of the 201 response. */
	private JsonNode submit(long amount) throws Exception {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("customerId", DecisionPublishingTests.customer(jdbc).toString());
		body.put("deviceFingerprint", "fp-" + UUID.randomUUID());
		body.put("type", "DEBIT");
		body.put("category", "grocery_pos");
		body.put("amount", amount);
		body.put("latitude", 3.4516);
		body.put("longitude", -76.5320);
		MockHttpServletResponse response = mvc
			.perform(post("/api/v1/transactions").contextPath("/api/v1")
				.header("Idempotency-Key", UUID.randomUUID().toString())
				.header(HttpHeaders.AUTHORIZATION, admin)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json.writeValueAsString(body)))
			.andReturn()
			.getResponse();
		assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(201);
		return json.readTree(response.getContentAsString()).get("decision");
	}

}
