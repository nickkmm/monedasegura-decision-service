package com.monedasegura.decision.dashboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.monedasegura.decision.TestcontainersConfiguration;
import com.monedasegura.decision.cases.CaseFixtures;
import com.monedasegura.decision.feature.OnlineStoreStatus;
import com.monedasegura.decision.rbac.RoleCode;
import com.monedasegura.decision.rbac.TestAuth;
import com.monedasegura.decision.rbac.TestAuth.TestUser;
import com.monedasegura.decision.scoring.ScoringHealth;
import com.monedasegura.decision.scoring.ScoringStatus;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Every window is far from the data other tests insert (around 2026), so shared-database rows never change the
 * counts. The breaker and Redis states are mocks; the health state is recorded on the real {@link ScoringHealth}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, TestAuth.class, CaseFixtures.class })
class DashboardMetricsTests {

	private static final String METRICS = """
			{"prAuc":0.71,"rocAuc":0.9,"precision":0.6,"recall":0.55,"rows":1000,"positives":100,
			"featureImportance":{"amount_vs_avg_30d":0.5,"is_new_device":0.3,"tx_count_1h":0.2}}""";

	private static final String METRICS_WITH_FAILED_GATE = """
			{"prAuc":0.74,"precision":0.62,"recall":0.58,"rows":1100,"positives":110,
			"featureImportance":{"amount_vs_avg_30d":0.45,"is_new_device":0.35,"tx_count_1h":0.2},
			"qualityGate":{"passed":false,"checks":[
			{"name":"MIN_NEW_LABELS","passed":true,"detail":"120 new labels"},
			{"name":"PR_AUC_NOT_WORSE","passed":true},
			{"name":"RECALL_NOT_WORSE","passed":false,"detail":"recall dropped 0.03"}]}}""";

	private static final String METRICS_WITH_PASSED_GATE = """
			{"prAuc":0.74,"precision":0.62,"recall":0.58,"featureImportance":{"amount_vs_avg_30d":1.0},
			"qualityGate":{"passed":true,"checks":[{"name":"RECALL_NOT_WORSE","passed":true}]}}""";

	@Autowired
	private MockMvc mvc;

	@Autowired
	private TestAuth auth;

	@Autowired
	private CaseFixtures fixtures;

	@Autowired
	private JsonMapper json;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private ScoringHealth scoringHealth;

	@MockitoBean
	private ScoringStatus scoringStatus;

	@MockitoBean
	private OnlineStoreStatus onlineStore;

	private TestUser analyst;

	private UUID customerId;

	private UUID deviceId;

	@BeforeEach
	void healthy() {
		when(scoringStatus.state()).thenReturn(CircuitBreaker.State.CLOSED);
		when(scoringStatus.lastStateChangeAt()).thenReturn(Instant.now().minusSeconds(3600));
		when(onlineStore.status()).thenReturn(OnlineStoreStatus.Status.AVAILABLE);
		scoringHealth.record("UP", "v2", Instant.now());
		jdbc.update("DELETE FROM model_version");
		analyst = auth.createUser(RoleCode.ANALYST);
		customerId = fixtures.customer();
		deviceId = fixtures.device();
	}

	@Test
	void countsTheOriginalDecisionsOfTheWindow() throws Exception {
		Instant from = Instant.parse("2031-01-01T00:00:00Z");
		String[] verdicts = { "APPROVE", "APPROVE", "APPROVE", "APPROVE", "APPROVE", "APPROVE", "REVIEW", "REVIEW",
				"REVIEW", "BLOCK" };
		for (int i = 0; i < verdicts.length; i++) {
			decision("ORIGINAL", verdicts[i], i < 2, (i + 1) * 10, from.plusSeconds(60 + i));
		}
		decision("REEVALUATION", "BLOCK", false, 5000, from.plusSeconds(30));

		JsonNode body = metrics(from, from.plus(Duration.ofHours(1)));

		assertThat(body.get("decisions").asLong()).isEqualTo(10);
		assertThat(body.get("verdicts").get("APPROVE").asLong()).isEqualTo(6);
		assertThat(body.get("verdicts").get("REVIEW").asLong()).isEqualTo(3);
		assertThat(body.get("verdicts").get("BLOCK").asLong()).isEqualTo(1);
		assertThat(body.get("verdicts").propertyNames()).containsExactlyInAnyOrder("APPROVE", "REVIEW", "BLOCK");
		assertThat(body.get("latencyMs").get("p50").asLong()).isBetween(54L, 56L);
		assertThat(body.get("latencyMs").get("p95").asLong()).isBetween(95L, 96L);
		assertThat(body.get("latencyMs").get("p99").asLong()).isBetween(99L, 100L);
		assertThat(body.get("degradedRate").asDouble()).isEqualTo(0.2);
		assertThat(body.get("from").asString()).isEqualTo("2031-01-01T00:00:00Z");
		assertThat(body.get("to").asString()).isEqualTo("2031-01-01T01:00:00Z");
	}

	@Test
	void theWindowIncludesFromAndExcludesTo() throws Exception {
		Instant from = Instant.parse("2032-01-01T00:00:00Z");
		Instant to = from.plus(Duration.ofHours(1));
		decision("ORIGINAL", "APPROVE", false, 10, from.minusMillis(1));
		decision("ORIGINAL", "REVIEW", false, 20, from);
		decision("ORIGINAL", "BLOCK", false, 30, to);

		JsonNode body = metrics(from, to);

		assertThat(body.get("decisions").asLong()).isEqualTo(1);
		assertThat(body.get("verdicts").get("REVIEW").asLong()).isEqualTo(1);
		assertThat(body.get("verdicts").get("APPROVE").asLong()).isZero();
		assertThat(body.get("verdicts").get("BLOCK").asLong()).isZero();
	}

	@Test
	void anEmptyWindowIsAllZeros() throws Exception {
		Instant from = Instant.parse("2033-01-01T00:00:00Z");

		for (JsonNode body : new JsonNode[] { metrics(from, from.plus(Duration.ofHours(1))), metrics(from, from) }) {
			assertThat(body.get("decisions").asLong()).isZero();
			assertThat(body.get("verdicts").get("APPROVE").asLong()).isZero();
			assertThat(body.get("verdicts").get("REVIEW").asLong()).isZero();
			assertThat(body.get("verdicts").get("BLOCK").asLong()).isZero();
			assertThat(body.get("latencyMs").get("p50").asLong()).isZero();
			assertThat(body.get("latencyMs").get("p95").asLong()).isZero();
			assertThat(body.get("latencyMs").get("p99").asLong()).isZero();
			assertThat(body.get("degradedRate").asDouble()).isZero();
		}
	}

	@Test
	void withoutBoundsTheWindowIsTheLast24Hours() throws Exception {
		JsonNode body = read(send(get("/api/v1/dashboard/metrics"), analyst));

		Instant from = Instant.parse(body.get("from").asString());
		Instant to = Instant.parse(body.get("to").asString());
		assertThat(Duration.between(to, Instant.now()).abs()).isLessThan(Duration.ofSeconds(5));
		assertThat(Duration.between(from, to)).isEqualTo(Duration.ofHours(24));
	}

	@Test
	void fromAfterToOrAnUnparseableFromIsABadRequest() throws Exception {
		MockHttpServletResponse reversed = send(get("/api/v1/dashboard/metrics").param("from", "2031-01-02T00:00:00Z")
			.param("to", "2031-01-01T00:00:00Z"), analyst);
		JsonNode problem = assertProblem(reversed, 400);
		assertThat(problem.get("errors").get(0).get("field").asString()).isEqualTo("from");

		assertProblem(send(get("/api/v1/dashboard/metrics").param("from", "yesterday"), analyst), 400);
	}

	@Test
	void needsDashboardRead() throws Exception {
		assertThat(send(get("/api/v1/dashboard/metrics"), analyst).getStatus()).isEqualTo(200);
		assertProblem(send(get("/api/v1/dashboard/metrics"), auth.createUser()), 403);
		MockHttpServletResponse anonymous = mvc.perform(get("/api/v1/dashboard/metrics").contextPath("/api/v1"))
			.andReturn()
			.getResponse();
		assertProblem(anonymous, 401);
	}

	@Test
	void openCasesCountsOpenAndInReviewWhateverTheWindow() throws Exception {
		fixtures.deleteAllCases();
		TestUser reviewer = auth.createUser(RoleCode.ANALYST);
		fixtures.newCase("REVIEW", 0.5);
		fixtures.newCase("BLOCK", 0.9, "IN_REVIEW", reviewer.id(), CaseFixtures.NOW);
		fixtures.newCase("REVIEW", 0.4, "RESOLVED", reviewer.id(), CaseFixtures.NOW);
		Instant from = Instant.parse("2034-01-01T00:00:00Z");

		JsonNode body = metrics(from, from.plus(Duration.ofHours(1)));

		assertThat(body.get("openCases").asLong()).isEqualTo(2);
	}

	@Test
	void activeModelIsTheActiveVersionAsGetModelsShowsIt() throws Exception {
		JsonNode none = metrics();
		assertThat(none.has("activeModel")).isTrue();
		assertThat(none.get("activeModel").isNull()).isTrue();

		Instant now = Instant.now();
		model("v1", METRICS, "RETIRED", now.minusSeconds(300));
		UUID active = model("v2", METRICS, "ACTIVE", now.minusSeconds(200));

		JsonNode activeModel = metrics().get("activeModel");

		assertThat(activeModel.get("id").asString()).isEqualTo(active.toString());
		assertThat(activeModel.get("version").asString()).isEqualTo("v2");
		assertThat(activeModel.get("status").asString()).isEqualTo("ACTIVE");
		JsonNode listed = read(send(get("/api/v1/models"), analyst));
		JsonNode entry = null;
		for (JsonNode model : listed) {
			if (model.get("id").asString().equals(active.toString())) {
				entry = model;
			}
		}
		assertThat(activeModel).isEqualTo(entry);
	}

	@Test
	void aFailedGateOnTheNewestCandidateRaisesOneAlert() throws Exception {
		Instant trainedAt = Instant.now().minusSeconds(100).truncatedTo(ChronoUnit.MICROS);
		model("v2", METRICS, "ACTIVE", trainedAt.minusSeconds(100));
		model("v3", METRICS_WITH_FAILED_GATE, "CANDIDATE", trainedAt);

		JsonNode alerts = metrics().get("alerts");

		assertThat(alerts).hasSize(1);
		assertThat(alerts.get(0).get("type").asString()).isEqualTo("QUALITY_GATE_FAILED");
		assertThat(Instant.parse(alerts.get(0).get("at").asString())).isEqualTo(trainedAt);
		assertThat(alerts.get(0).get("message").asString()).contains("v3").contains("RECALL_NOT_WORSE")
			.doesNotContain("MIN_NEW_LABELS");
	}

	@Test
	void anOpenBreakerRaisesScoringUnavailable() throws Exception {
		Instant openedAt = Instant.parse("2026-11-29T09:00:00Z");
		when(scoringStatus.state()).thenReturn(CircuitBreaker.State.OPEN);
		when(scoringStatus.lastStateChangeAt()).thenReturn(openedAt);

		JsonNode alerts = metrics().get("alerts");

		assertThat(alerts).hasSize(1);
		assertThat(alerts.get(0).get("type").asString()).isEqualTo("SCORING_UNAVAILABLE");
		assertThat(Instant.parse(alerts.get(0).get("at").asString())).isEqualTo(openedAt);
		assertThat(alerts.get(0).get("message").asString()).isNotBlank();
	}

	@Test
	void aHealthCheckWithNoActiveModelRaisesScoringUnavailable() throws Exception {
		Instant since = Instant.parse("2026-11-29T08:00:00Z");
		scoringHealth.record(ScoringHealth.UNREACHABLE, null, since);
		scoringHealth.record("DEGRADED", null, since.plusSeconds(30));

		JsonNode alerts = metrics().get("alerts");

		assertThat(alerts).hasSize(1);
		assertThat(alerts.get(0).get("type").asString()).isEqualTo("SCORING_UNAVAILABLE");
		assertThat(Instant.parse(alerts.get(0).get("at").asString())).isEqualTo(since);
	}

	@Test
	void bothScoringCausesGiveOneAlertAtTheEarlierTime() throws Exception {
		Instant since = Instant.parse("2026-11-29T08:00:00Z");
		scoringHealth.record("DEGRADED", null, since);
		when(scoringStatus.state()).thenReturn(CircuitBreaker.State.OPEN);
		when(scoringStatus.lastStateChangeAt()).thenReturn(since.plusSeconds(600));

		JsonNode alerts = metrics().get("alerts");

		assertThat(alerts).hasSize(1);
		assertThat(alerts.get(0).get("type").asString()).isEqualTo("SCORING_UNAVAILABLE");
		assertThat(Instant.parse(alerts.get(0).get("at").asString())).isEqualTo(since);
	}

	@Test
	void anUnavailableRedisRaisesRedisUnavailable() throws Exception {
		when(onlineStore.status()).thenReturn(OnlineStoreStatus.Status.UNAVAILABLE);
		Instant before = Instant.now();

		JsonNode alerts = metrics().get("alerts");

		assertThat(alerts).hasSize(1);
		assertThat(alerts.get(0).get("type").asString()).isEqualTo("REDIS_UNAVAILABLE");
		assertThat(Instant.parse(alerts.get(0).get("at").asString())).isBetween(before, Instant.now());
	}

	@Test
	void alertsAreOrderedByType() throws Exception {
		model("v3", METRICS_WITH_FAILED_GATE, "CANDIDATE", Instant.now());
		when(scoringStatus.state()).thenReturn(CircuitBreaker.State.OPEN);
		when(onlineStore.status()).thenReturn(OnlineStoreStatus.Status.UNAVAILABLE);

		JsonNode alerts = metrics().get("alerts");

		assertThat(alerts).hasSize(3);
		assertThat(alerts.get(0).get("type").asString()).isEqualTo("QUALITY_GATE_FAILED");
		assertThat(alerts.get(1).get("type").asString()).isEqualTo("SCORING_UNAVAILABLE");
		assertThat(alerts.get(2).get("type").asString()).isEqualTo("REDIS_UNAVAILABLE");
	}

	@Test
	void nothingWrongMeansNoAlerts() throws Exception {
		Instant now = Instant.now();
		model("v2", METRICS, "ACTIVE", now.minusSeconds(300));
		model("v3", METRICS_WITH_PASSED_GATE, "CANDIDATE", now.minusSeconds(200));
		when(onlineStore.status()).thenReturn(OnlineStoreStatus.Status.REBUILDING);
		assertThat(metrics().get("alerts")).isEmpty();

		jdbc.update("DELETE FROM model_version");
		model("v3", METRICS_WITH_FAILED_GATE, "RETIRED", now.minusSeconds(300));
		model("v4", METRICS, "ACTIVE", now.minusSeconds(200));
		JsonNode alerts = metrics().get("alerts");
		assertThat(alerts.isArray()).isTrue();
		assertThat(alerts).isEmpty();
	}

	private void decision(String kind, String verdict, boolean degraded, int latencyMs, Instant decidedAt) {
		UUID transactionId = fixtures.transaction(customerId, deviceId, 250_000, decidedAt);
		fixtures.decision(transactionId, kind, verdict, degraded, latencyMs, decidedAt);
	}

	private UUID model(String version, String metrics, String status, Instant trainedAt) {
		UUID id = UUID.randomUUID();
		jdbc.update("""
				INSERT INTO model_version (id, version, trigger, algorithm, metrics_json, artifact_uri,
				    artifact_sha256, status, trained_at)
				VALUES (?, ?, 'SCHEDULED', 'LIGHTGBM', ?::jsonb, ?, ?, ?, ?)""", id, version, metrics,
				"s3://models/" + version + "/model.txt", (version + "0".repeat(64)).substring(0, 64), status,
				Timestamp.from(trainedAt));
		return id;
	}

	private JsonNode metrics() throws Exception {
		return read(send(get("/api/v1/dashboard/metrics"), analyst));
	}

	private JsonNode metrics(Instant from, Instant to) throws Exception {
		return read(send(
				get("/api/v1/dashboard/metrics").param("from", from.toString()).param("to", to.toString()),
				analyst));
	}

	private MockHttpServletResponse send(MockHttpServletRequestBuilder request, TestUser user) throws Exception {
		return mvc.perform(request.contextPath("/api/v1").header(HttpHeaders.AUTHORIZATION, user.authorization()))
			.andReturn()
			.getResponse();
	}

	private JsonNode read(MockHttpServletResponse response) throws Exception {
		assertThat(response.getStatus()).isEqualTo(200);
		assertThat(response.getContentType()).startsWith(MediaType.APPLICATION_JSON_VALUE);
		return json.readTree(response.getContentAsString());
	}

	private JsonNode assertProblem(MockHttpServletResponse response, int status) throws Exception {
		assertThat(response.getStatus()).isEqualTo(status);
		assertThat(response.getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		return json.readTree(response.getContentAsString());
	}

}
