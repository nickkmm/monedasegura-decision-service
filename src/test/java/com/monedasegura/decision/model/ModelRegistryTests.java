package com.monedasegura.decision.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.monedasegura.decision.TestcontainersConfiguration;
import com.monedasegura.decision.model.ModelFixtures.Seeded;
import com.monedasegura.decision.rbac.RoleCode;
import com.monedasegura.decision.rbac.TestAuth;
import com.monedasegura.decision.rbac.TestAuth.TestUser;
import com.monedasegura.decision.scoring.ScoringStub;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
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
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, TestAuth.class })
class ModelRegistryTests {

	private static final String TOKEN = "test-only-scoring-token-7d3a";

	private static final ScoringStub stub = new ScoringStub().start();

	@Autowired
	private MockMvc mvc;

	@Autowired
	private TestAuth auth;

	@Autowired
	private JsonMapper json;

	@Autowired
	private JdbcTemplate jdbc;

	private ModelFixtures fixtures;

	private TestUser trainer;

	private Seeded seeded;

	@DynamicPropertySource
	static void scoringService(DynamicPropertyRegistry registry) {
		registry.add("scoring.base-url", stub::baseUrl);
		registry.add("scoring.token", () -> TOKEN);
	}

	@AfterAll
	static void stopStub() {
		stub.stop();
	}

	@BeforeEach
	void seed() {
		stub.reset();
		jdbc.update("DELETE FROM model_version");
		fixtures = new ModelFixtures(jdbc);
		trainer = auth.createUser(RoleCode.DATA_SCIENTIST);
		seeded = fixtures.seed(trainer.id());
	}

	@Test
	void listsEveryVersionNewestFirstInTheContractShape() throws Exception {
		TestUser analyst = auth.createUser(RoleCode.ANALYST);

		MockHttpServletResponse response = send(get("/api/v1/models"), analyst);

		assertThat(response.getStatus()).isEqualTo(200);
		assertThat(response.getContentType()).startsWith(MediaType.APPLICATION_JSON_VALUE);
		JsonNode models = json.readTree(response.getContentAsString());
		List<String> versions = new ArrayList<>();
		models.forEach(model -> versions.add(model.get("version").asString()));
		assertThat(versions).containsExactly("v3", "v2", "v1");

		JsonNode v3 = models.get(0);
		assertThat(v3.get("id").asString()).isEqualTo(seeded.v3().toString());
		assertThat(v3.get("algorithm").asString()).isEqualTo("LIGHTGBM");
		assertThat(v3.get("trigger").asString()).isEqualTo("MANUAL");
		assertThat(v3.get("status").asString()).isEqualTo("CANDIDATE");
		assertThat(v3.get("trainedAt").asString()).matches("\\d{4}-\\d{2}-\\d{2}T.*Z");
		assertThat(v3.get("metrics").get("prAuc").asDouble()).isEqualTo(0.74);
		assertThat(v3.get("metrics").has("rocAuc")).isFalse();
		assertThat(v3.get("metrics").get("featureImportance").propertyNames())
			.containsExactlyInAnyOrder("amount_vs_avg_30d", "is_new_device", "tx_count_1h");
		assertThat(v3.get("metrics").get("featureImportance").get("is_new_device").asDouble()).isEqualTo(0.35);
		assertThat(v3.get("qualityGate").get("passed").asBoolean()).isFalse();
		assertThat(v3.get("qualityGate").get("checks").get(0).get("name").asString()).isEqualTo("MIN_NEW_LABELS");
		assertThat(v3.get("qualityGate").get("checks").get(1).has("detail")).isFalse();
		assertThat(v3.get("trainedBy").get("id").asString()).isEqualTo(trainer.id().toString());
		assertThat(v3.get("trainedBy").get("fullName").asString()).isEqualTo("Test User");

		JsonNode v2 = models.get(1);
		assertThat(v2.has("trainedBy")).isTrue();
		assertThat(v2.get("trainedBy").isNull()).isTrue();
		assertThat(v2.has("qualityGate")).isFalse();
		assertThat(v2.get("metrics").get("rocAuc").asDouble()).isEqualTo(0.9);
		assertThat(v2.get("metrics").get("rows").asInt()).isEqualTo(1000);
		assertThat(v2.get("metrics").get("positives").asInt()).isEqualTo(100);
	}

	@Test
	void anAuditorCanListButAUserWithoutModelReadCannot() throws Exception {
		assertThat(send(get("/api/v1/models"), auth.createUser(RoleCode.AUDITOR)).getStatus()).isEqualTo(200);

		assertProblem(send(get("/api/v1/models"), auth.createUser()), 403);
	}

	@Test
	void activatingTheCandidateLoadsItAndRetiresThePreviousActive() throws Exception {
		stub.answer("PUT", "/active-model", 200, "{\"version\":\"v3\",\"loadedAt\":\"2026-11-29T10:00:00Z\"}");

		MockHttpServletResponse response = send(activate(seeded.v3()), trainer);

		assertThat(response.getStatus()).isEqualTo(200);
		JsonNode body = json.readTree(response.getContentAsString());
		assertThat(body.get("id").asString()).isEqualTo(seeded.v3().toString());
		assertThat(body.get("status").asString()).isEqualTo("ACTIVE");
		assertThat(body.get("trainedBy").get("id").asString()).isEqualTo(trainer.id().toString());

		List<ScoringStub.Request> puts = stub.requests("PUT", "/active-model");
		assertThat(puts).hasSize(1);
		assertThat(puts.getFirst().headers().getFirst("X-Service-Token")).isEqualTo(TOKEN);
		JsonNode sent = json.readTree(puts.getFirst().body());
		assertThat(sent.propertyNames()).containsExactlyInAnyOrder("version", "artifactUri", "sha256");
		assertThat(sent.get("version").asString()).isEqualTo("v3");
		assertThat(sent.get("artifactUri").asString()).isEqualTo(ModelFixtures.artifactUri("v3"));
		assertThat(sent.get("sha256").asString()).isEqualTo(ModelFixtures.sha256("v3"));

		assertThat(fixtures.status(seeded.v3())).isEqualTo("ACTIVE");
		assertThat(fixtures.status(seeded.v2())).isEqualTo("RETIRED");
		assertThat(fixtures.status(seeded.v1())).isEqualTo("RETIRED");
		assertThat(fixtures.activeCount()).isEqualTo(1);
	}

	@Test
	void aUserWithoutModelTrainCannotActivate() throws Exception {
		stub.answer("PUT", "/active-model", 200, "{\"version\":\"v3\",\"loadedAt\":\"2026-11-29T10:00:00Z\"}");

		assertProblem(send(activate(seeded.v3()), auth.createUser(RoleCode.ANALYST)), 403);

		assertThat(stub.requests("PUT", "/active-model")).isEmpty();
		assertThat(fixtures.status(seeded.v3())).isEqualTo("CANDIDATE");
	}

	@Test
	void onlyACandidateCanBeActivated() throws Exception {
		stub.answer("PUT", "/active-model", 200, "{\"version\":\"v2\",\"loadedAt\":\"2026-11-29T10:00:00Z\"}");

		JsonNode active = assertProblem(send(activate(seeded.v2()), trainer), 409);
		assertThat(active.get("detail").asString()).contains("v2");
		assertProblem(send(activate(seeded.v1()), trainer), 409);

		assertThat(stub.requests("PUT", "/active-model")).isEmpty();
		assertThat(fixtures.status(seeded.v2())).isEqualTo("ACTIVE");
		assertThat(fixtures.status(seeded.v1())).isEqualTo("RETIRED");
	}

	@Test
	void anUnknownVersionIsNotFound() throws Exception {
		assertProblem(send(activate(UUID.randomUUID()), trainer), 404);

		assertThat(stub.requests("PUT", "/active-model")).isEmpty();
	}

	@Test
	void aScoringFailureChangesNothing() throws Exception {
		stub.answer("PUT", "/active-model", 422,
				"{\"title\":\"Unprocessable Content\",\"status\":422,\"detail\":\"sha256 mismatch\"}");

		JsonNode problem = assertProblem(send(activate(seeded.v3()), trainer), 409);

		assertThat(problem.get("detail").asString()).contains("v3").contains("sha256 mismatch");
		assertThat(stub.requests("PUT", "/active-model")).hasSize(1);
		assertThat(fixtures.status(seeded.v3())).isEqualTo("CANDIDATE");
		assertThat(fixtures.status(seeded.v2())).isEqualTo("ACTIVE");
		assertThat(fixtures.activeCount()).isEqualTo(1);
	}

	private static MockHttpServletRequestBuilder activate(UUID id) {
		return post("/api/v1/models/{modelId}/activate", id);
	}

	private MockHttpServletResponse send(MockHttpServletRequestBuilder request, TestUser user) throws Exception {
		return mvc.perform(request.contextPath("/api/v1").header(HttpHeaders.AUTHORIZATION, user.authorization()))
			.andReturn()
			.getResponse();
	}

	private JsonNode assertProblem(MockHttpServletResponse response, int status) throws Exception {
		assertThat(response.getStatus()).isEqualTo(status);
		assertThat(response.getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		return json.readTree(response.getContentAsString());
	}

}
