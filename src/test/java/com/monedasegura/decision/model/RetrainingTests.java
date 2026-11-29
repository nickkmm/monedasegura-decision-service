package com.monedasegura.decision.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.monedasegura.decision.TestcontainersConfiguration;
import com.monedasegura.decision.feature.FeatureCatalog;
import com.monedasegura.decision.model.ModelVersionResponse.Check;
import com.monedasegura.decision.rbac.RoleCode;
import com.monedasegura.decision.rbac.TestAuth;
import com.monedasegura.decision.rbac.TestAuth.TestUser;
import com.monedasegura.decision.scoring.ScoringStub;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, TestAuth.class })
class RetrainingTests {

	private static final ScoringStub stub = new ScoringStub().start();

	private static final String LOADED = "{\"version\":\"vX\",\"loadedAt\":\"2026-11-29T10:00:00Z\"}";

	@Autowired
	private RetrainingService retraining;

	@Autowired
	private TrainingSetBuilder trainingSet;

	@Autowired
	private MockMvc mvc;

	@Autowired
	private TestAuth auth;

	@Autowired
	private JsonMapper json;

	@Autowired
	private JdbcClient jdbcClient;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private ApplicationContext context;

	private RetrainingFixtures fixtures;

	@DynamicPropertySource
	static void scoringService(DynamicPropertyRegistry registry) {
		registry.add("scoring.base-url", stub::baseUrl);
	}

	@AfterAll
	static void stopStub() {
		stub.stop();
	}

	@BeforeEach
	void clean() {
		stub.reset();
		fixtures = new RetrainingFixtures(jdbcClient, json);
		fixtures.clean();
		trainingSet.clearSeedCache();
	}

	@Test
	void theFirstRunPassesTheGateAndBecomesActive() {
		fixtures.resolvedCase("CONFIRMED_FRAUD", Instant.now());
		fixtures.seedTransaction(fixtures.customer(), "DEBIT", "DATASET_FRAUD", 50_000, Instant.now());
		stubTrained(0.71, 0.55);
		stub.answer("PUT", "/active-model", 200, LOADED);
		TestUser user = auth.createUser(RoleCode.DATA_SCIENTIST);

		ModelVersionResponse v1 = retraining.run(ModelTrigger.MANUAL, user.id());

		assertThat(v1.version()).isEqualTo("v1");
		assertThat(v1.status()).isEqualTo(ModelStatus.ACTIVE);
		assertThat(v1.trigger()).isEqualTo(ModelTrigger.MANUAL);
		assertThat(v1.qualityGate().passed()).isTrue();
		assertThat(v1.qualityGate().checks()).extracting(Check::name)
			.containsExactly("MIN_NEW_LABELS", "PR_AUC_NOT_WORSE", "RECALL_NOT_WORSE");
		assertThat(v1.qualityGate().checks()).allSatisfy(check -> {
			assertThat(check.passed()).isTrue();
			assertThat(check.detail()).contains("No active model");
		});
		assertThat(stub.requests("PUT", "/active-model")).hasSize(1);

		JsonNode sent = json.readTree(stub.requests("POST", "/retrain").getFirst().body());
		assertThat(sent.get("version").asString()).isEqualTo("v1");
		assertThat(sent.get("trigger").asString()).isEqualTo("MANUAL");
		assertThat(sent.get("randomSeed").asInt()).isEqualTo(42);
		assertThat(sent.has("validationFraction")).isFalse();
		assertThat(sent.get("rows")).hasSize(2);
		sent.get("rows").forEach(row -> {
			assertThat(row.propertyNames()).containsExactlyInAnyOrder("features", "label");
			assertThat(row.get("features").propertyNames())
				.containsExactlyInAnyOrderElementsOf(FeatureCatalog.vectorNames());
		});
		assertThat(stub.requests("POST", "/retrain").getFirst().body()).doesNotContain("\"scenario\"")
			.doesNotContain("\"source\"");
	}

	@Test
	void aWorsePrAucStaysCandidateAndKeepsTheActiveModel() {
		stubTrained(0.71, 0.55);
		stub.answer("PUT", "/active-model", 200, LOADED);
		retraining.run(ModelTrigger.SCHEDULED, null);
		for (int i = 0; i < 50; i++) {
			fixtures.resolvedCase("DISMISSED", Instant.now().plusSeconds(60));
		}
		stubTrained(0.68, 0.55);

		ModelVersionResponse v2 = retraining.run(ModelTrigger.SCHEDULED, null);

		assertThat(v2.version()).isEqualTo("v2");
		assertThat(v2.status()).isEqualTo(ModelStatus.CANDIDATE);
		assertThat(v2.trainedBy()).isNull();
		assertThat(v2.qualityGate().passed()).isFalse();
		assertThat(check(v2, "MIN_NEW_LABELS").passed()).isTrue();
		Check prAuc = check(v2, "PR_AUC_NOT_WORSE");
		assertThat(prAuc.passed()).isFalse();
		assertThat(prAuc.detail()).isEqualTo("candidate 0.6800 vs active 0.7100");
		assertThat(check(v2, "RECALL_NOT_WORSE").passed()).isTrue();
		assertThat(stub.requests("PUT", "/active-model")).hasSize(1);
		assertThat(statusOf("v1")).isEqualTo("ACTIVE");
		assertThat(statusOf("v2")).isEqualTo("CANDIDATE");
		assertThat(jdbc.queryForObject("SELECT count(*) FROM model_version WHERE status = 'ACTIVE'", Integer.class))
			.isEqualTo(1);
		JsonNode stored = json.readTree(jdbc.queryForObject(
				"SELECT metrics_json::text FROM model_version WHERE version = 'v2'", String.class));
		assertThat(stored.get("qualityGate")).isEqualTo(json.valueToTree(v2.qualityGate()));
		assertThat(stored.get("prAuc").asDouble()).isEqualTo(0.68);
	}

	@Test
	void minNewLabelsCountsOnlyCasesResolvedAfterTheActiveModel() {
		Instant trainedAt = Instant.now().minus(Duration.ofHours(1));
		new ModelFixtures(jdbc).insert(null, "v1", "SCHEDULED", ModelFixtures.METRICS, "ACTIVE", trainedAt);
		for (int i = 0; i < 3; i++) {
			fixtures.resolvedCase("DISMISSED", trainedAt.minus(Duration.ofMinutes(5)));
		}
		for (int i = 0; i < 49; i++) {
			fixtures.resolvedCase("CONFIRMED_FRAUD", trainedAt.plus(Duration.ofMinutes(5)));
		}
		stubTrained(0.71, 0.55);

		ModelVersionResponse v2 = retraining.run(ModelTrigger.SCHEDULED, null);

		Check failed = check(v2, "MIN_NEW_LABELS");
		assertThat(failed.passed()).isFalse();
		assertThat(failed.detail()).isEqualTo("49 cases resolved since v1; need 50");
		assertThat(v2.status()).isEqualTo(ModelStatus.CANDIDATE);

		fixtures.resolvedCase("CONFIRMED_FRAUD", trainedAt.plus(Duration.ofMinutes(5)));
		stubTrained(0.71, 0.55);
		stub.answer("PUT", "/active-model", 200, LOADED);

		ModelVersionResponse v3 = retraining.run(ModelTrigger.SCHEDULED, null);

		assertThat(check(v3, "MIN_NEW_LABELS").passed()).isTrue();
		assertThat(check(v3, "MIN_NEW_LABELS").detail()).isEqualTo("50 cases resolved since v1; need 50");
		assertThat(v3.qualityGate().passed()).isTrue();
		assertThat(v3.status()).isEqualTo(ModelStatus.ACTIVE);
		assertThat(statusOf("v1")).isEqualTo("RETIRED");
	}

	@Test
	void recallMayDropByExactlyTwoPoints() {
		// Active recall is 0.55: 0.55 - 0.02 is not exact in binary floating point.
		new ModelFixtures(jdbc).insert(null, "v1", "SCHEDULED", ModelFixtures.METRICS, "ACTIVE",
				Instant.now().minusSeconds(60));
		stubTrained(0.71, 0.53);

		Check atLimit = check(retraining.run(ModelTrigger.SCHEDULED, null), "RECALL_NOT_WORSE");

		assertThat(atLimit.passed()).isTrue();
		assertThat(atLimit.detail()).isEqualTo("candidate 0.5300 vs active 0.5500 - 0.02");

		stubTrained(0.71, 0.5299);

		Check belowLimit = check(retraining.run(ModelTrigger.SCHEDULED, null), "RECALL_NOT_WORSE");

		assertThat(belowLimit.passed()).isFalse();
		assertThat(belowLimit.detail()).isEqualTo("candidate 0.5299 vs active 0.5500 - 0.02");
	}

	@Test
	void theVersionFollowsTheHighestNumberEvenWithGaps() {
		ModelFixtures models = new ModelFixtures(jdbc);
		models.insert(null, "v7", "SCHEDULED", ModelFixtures.METRICS, "RETIRED", Instant.now().minusSeconds(120));
		models.insert(null, "v3", "SCHEDULED", ModelFixtures.METRICS, "ACTIVE", Instant.now().minusSeconds(60));
		stubTrained(0.5, 0.1);

		assertThat(retraining.run(ModelTrigger.SCHEDULED, null).version()).isEqualTo("v8");
	}

	@Test
	void aDataScientistRetrainsThroughTheEndpoint() throws Exception {
		stubTrained(0.71, 0.55);
		stub.answer("PUT", "/active-model", 200, LOADED);
		TestUser scientist = auth.createUser(RoleCode.DATA_SCIENTIST);

		MockHttpServletResponse response = retrain(scientist);

		assertThat(response.getStatus()).isEqualTo(201);
		assertThat(response.getContentType()).startsWith(MediaType.APPLICATION_JSON_VALUE);
		JsonNode body = json.readTree(response.getContentAsString());
		assertThat(body.get("version").asString()).isEqualTo("v1");
		assertThat(body.get("trigger").asString()).isEqualTo("MANUAL");
		assertThat(body.get("status").asString()).isEqualTo("ACTIVE");
		assertThat(body.get("trainedBy").get("id").asString()).isEqualTo(scientist.id().toString());
		assertThat(body.get("qualityGate").isObject()).isTrue();
		assertThat(body.get("qualityGate").get("checks")).hasSize(3);
	}

	@Test
	void aSecondRunWhileOneIsInProgressIsAConflict() throws Exception {
		stubTrained(0.71, 0.55, 1500);
		stub.answer("PUT", "/active-model", 200, LOADED);
		TestUser scientist = auth.createUser(RoleCode.DATA_SCIENTIST);
		CompletableFuture<ModelVersionResponse> first = CompletableFuture
			.supplyAsync(() -> retraining.run(ModelTrigger.MANUAL, scientist.id()));
		long deadline = System.nanoTime() + Duration.ofSeconds(10).toNanos();
		while (stub.requests("POST", "/retrain").isEmpty() && System.nanoTime() < deadline) {
			Thread.sleep(20);
		}
		assertThat(stub.requests("POST", "/retrain")).hasSize(1);

		JsonNode conflict = assertProblem(retrain(scientist), 409);

		assertThat(conflict.get("detail").asString()).isEqualTo("A retraining run is already in progress");
		assertThat(stub.requests("POST", "/retrain")).hasSize(1);
		assertThat(first.get(30, TimeUnit.SECONDS).version()).isEqualTo("v1");

		stubTrained(0.71, 0.55);
		MockHttpServletResponse next = retrain(scientist);

		assertThat(next.getStatus()).isEqualTo(201);
		assertThat(json.readTree(next.getContentAsString()).get("version").asString()).isEqualTo("v2");
	}

	@Test
	void anUnavailableScoringServiceIsA503AndRegistersNothing() throws Exception {
		stub.answer("POST", "/retrain", 500, "{\"title\":\"Internal Server Error\",\"status\":500}");

		JsonNode problem = assertProblem(retrain(auth.createUser(RoleCode.DATA_SCIENTIST)), 503);

		assertThat(problem.get("status").asInt()).isEqualTo(503);
		assertThat(modelCount()).isZero();
		assertThat(stub.requests("PUT", "/active-model")).isEmpty();
	}

	@Test
	void aScoringConflictOrRejectionIsA409WithItsDetail() throws Exception {
		TestUser scientist = auth.createUser(RoleCode.DATA_SCIENTIST);
		stub.answer("POST", "/retrain", 409,
				"{\"title\":\"Conflict\",\"status\":409,\"detail\":\"Version v1 already exists\"}");

		JsonNode exists = assertProblem(retrain(scientist), 409);

		assertThat(exists.get("detail").asString()).contains("Version v1 already exists");

		stub.answer("POST", "/retrain", 422,
				"{\"title\":\"Unprocessable Content\",\"status\":422,\"detail\":\"Only one class in the rows\"}");

		JsonNode rejected = assertProblem(retrain(scientist), 409);

		assertThat(rejected.get("detail").asString()).contains("Only one class in the rows");
		assertThat(modelCount()).isZero();
	}

	@Test
	void aUserWithoutModelTrainCannotRetrain() throws Exception {
		stubTrained(0.71, 0.55);

		assertProblem(retrain(auth.createUser(RoleCode.ANALYST)), 403);

		assertThat(stub.requests("POST", "/retrain")).isEmpty();
		assertThat(modelCount()).isZero();
	}

	@Test
	void theTestConfigurationHasNoScheduledOrBootstrapRetraining() {
		assertThat(context.getBeansOfType(RetrainingScheduling.class)).isEmpty();
		assertThat(context.getBeansOfType(RetrainingBootstrap.class)).isEmpty();
		assertThat(context.getBeansOfType(RetrainingService.class)).hasSize(1);
	}

	private void stubTrained(double prAuc, double recall) {
		stubTrained(prAuc, recall, 0);
	}

	// A unique artifact per answer: artifact_uri is unique.
	private void stubTrained(double prAuc, double recall, long delayMillis) {
		String artifact = "s3://models/test-" + UUID.randomUUID() + "/model.txt";
		Map<String, Object> body = Map.of("version", "ignored", "algorithm", "LIGHTGBM", "artifactUri", artifact,
				"sha256", "a".repeat(64), "featureSchemaVersion", "v1", "metrics",
				Map.of("prAuc", prAuc, "rocAuc", 0.9, "precision", 0.6, "recall", recall, "rows", 1000, "positives",
						100, "featureImportance", Map.of("amount", 1.0)));
		stub.answer("POST", "/retrain", 201, json.writeValueAsString(body), delayMillis);
	}

	private static Check check(ModelVersionResponse model, String name) {
		return model.qualityGate().checks().stream().filter(c -> c.name().equals(name)).findFirst().orElseThrow();
	}

	private String statusOf(String version) {
		return jdbc.queryForObject("SELECT status FROM model_version WHERE version = ?", String.class, version);
	}

	private int modelCount() {
		return jdbc.queryForObject("SELECT count(*) FROM model_version", Integer.class);
	}

	private MockHttpServletResponse retrain(TestUser user) throws Exception {
		return mvc
			.perform(post("/api/v1/models/retrain").contextPath("/api/v1")
				.header(HttpHeaders.AUTHORIZATION, user.authorization()))
			.andReturn()
			.getResponse();
	}

	private JsonNode assertProblem(MockHttpServletResponse response, int status) throws Exception {
		assertThat(response.getStatus()).isEqualTo(status);
		assertThat(response.getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		return json.readTree(response.getContentAsString());
	}

}
