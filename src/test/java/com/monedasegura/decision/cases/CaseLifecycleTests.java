package com.monedasegura.decision.cases;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.monedasegura.decision.TestcontainersConfiguration;
import com.monedasegura.decision.cases.CaseFixtures.CreatedCase;
import com.monedasegura.decision.rbac.RoleCode;
import com.monedasegura.decision.rbac.TestAuth;
import com.monedasegura.decision.rbac.TestAuth.TestUser;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, TestAuth.class, CaseFixtures.class })
class CaseLifecycleTests {

	@Autowired
	private MockMvc mvc;

	@Autowired
	private TestAuth auth;

	@Autowired
	private CaseFixtures fixtures;

	@Autowired
	private JsonMapper json;

	private TestUser analyst;

	private TestUser otherAnalyst;

	@BeforeEach
	void setUp() {
		analyst = auth.createUser(RoleCode.ANALYST);
		otherAnalyst = auth.createUser(RoleCode.ANALYST);
	}

	@Test
	void takeAssignsAnOpenCaseToTheCaller() throws Exception {
		CreatedCase created = fixtures.newCase("BLOCK", 0.95);

		MockHttpServletResponse response = take(created.id(), analyst);

		assertThat(response.getStatus()).isEqualTo(200);
		JsonNode summary = json.readTree(response.getContentAsString());
		assertThat(summary.get("id").asString()).isEqualTo(created.id().toString());
		assertThat(summary.get("status").asString()).isEqualTo("IN_REVIEW");
		assertThat(summary.at("/assignedTo/id").asString()).isEqualTo(analyst.id().toString());
		assertThat(summary.at("/customer/maskedDocument").asString()).isEqualTo("****4821");
		assertThat(fixtures.row("fraud_case", created.id()).get("assigned_to_id")).isEqualTo(analyst.id());
	}

	@Test
	void takingATakenCaseAgainIs409() throws Exception {
		CreatedCase created = fixtures.newCase("REVIEW", 0.7);
		assertThat(take(created.id(), analyst).getStatus()).isEqualTo(200);

		for (TestUser user : List.of(analyst, otherAnalyst)) {
			MockHttpServletResponse again = take(created.id(), user);

			assertThat(again.getStatus()).isEqualTo(409);
			assertThat(again.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		}
		assertThat(fixtures.row("fraud_case", created.id()).get("assigned_to_id")).isEqualTo(analyst.id());
	}

	@Test
	void takingAnUnknownCaseIs404() throws Exception {
		MockHttpServletResponse response = take(UUID.randomUUID(), analyst);

		assertThat(response.getStatus()).isEqualTo(404);
		assertThat(response.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
	}

	@Test
	void concurrentTakesHaveExactlyOneWinner() throws Exception {
		CreatedCase created = fixtures.newCase("BLOCK", 0.91);
		CountDownLatch start = new CountDownLatch(1);
		ExecutorService pool = Executors.newFixedThreadPool(2);
		try {
			List<Future<Integer>> results = new ArrayList<>();
			for (TestUser user : List.of(analyst, otherAnalyst)) {
				Callable<Integer> call = () -> {
					start.await();
					return take(created.id(), user).getStatus();
				};
				results.add(pool.submit(call));
			}
			start.countDown();
			int first = results.get(0).get();
			int second = results.get(1).get();

			assertThat(List.of(first, second)).containsExactlyInAnyOrder(200, 409);
			UUID winner = (first == 200) ? analyst.id() : otherAnalyst.id();
			Map<String, Object> row = fixtures.row("fraud_case", created.id());
			assertThat(row.get("assigned_to_id")).isEqualTo(winner);
			assertThat(row.get("status")).isEqualTo("IN_REVIEW");
		}
		finally {
			pool.shutdownNow();
		}
	}

	@Test
	void theAssigneeResolvesWithoutTouchingTheTransactionOrDecision() throws Exception {
		CreatedCase created = fixtures.newCase("BLOCK", 0.95);
		Map<String, Object> transactionBefore = fixtures.row("transaction", created.transactionId());
		Map<String, Object> decisionBefore = fixtures.row("decision", created.decisionId());
		assertThat(take(created.id(), analyst).getStatus()).isEqualTo(200);

		MockHttpServletResponse response = resolve(created.id(), analyst,
				"{\"label\":\"CONFIRMED_FRAUD\",\"notes\":\"Customer confirmed the transfer was not theirs\"}");

		assertThat(response.getStatus()).isEqualTo(200);
		JsonNode summary = json.readTree(response.getContentAsString());
		assertThat(summary.get("status").asString()).isEqualTo("RESOLVED");
		assertThat(summary.get("label").asString()).isEqualTo("CONFIRMED_FRAUD");
		assertThat(summary.get("resolvedAt").isNull()).isFalse();
		assertThat(summary.at("/assignedTo/id").asString()).isEqualTo(analyst.id().toString());
		Map<String, Object> row = fixtures.row("fraud_case", created.id());
		assertThat(row.get("notes")).isEqualTo("Customer confirmed the transfer was not theirs");
		assertThat(fixtures.row("transaction", created.transactionId())).isEqualTo(transactionBefore);
		assertThat(fixtures.row("decision", created.decisionId())).isEqualTo(decisionBefore);

		String analystToken = analyst.authorization();
		assertThat(queueIds("", analystToken)).doesNotContain(created.id().toString());
		assertThat(queueIds("?status=RESOLVED", analystToken)).contains(created.id().toString());
	}

	@Test
	void resolvingWithoutNotesStoresNull() throws Exception {
		CreatedCase created = fixtures.newCase("REVIEW", 0.7);
		take(created.id(), analyst);

		MockHttpServletResponse response = resolve(created.id(), analyst, "{\"label\":\"DISMISSED\"}");

		assertThat(response.getStatus()).isEqualTo(200);
		assertThat(json.readTree(response.getContentAsString()).get("label").asString()).isEqualTo("DISMISSED");
		assertThat(fixtures.row("fraud_case", created.id()).get("notes")).isNull();
	}

	@Test
	void anotherAnalystCannotResolve() throws Exception {
		CreatedCase created = fixtures.newCase("REVIEW", 0.7);
		take(created.id(), analyst);

		MockHttpServletResponse response = resolve(created.id(), otherAnalyst, "{\"label\":\"DISMISSED\"}");

		assertThat(response.getStatus()).isEqualTo(403);
		assertThat(response.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		assertThat(fixtures.row("fraud_case", created.id()).get("status")).isEqualTo("IN_REVIEW");
	}

	@Test
	void resolvingAnOpenOrResolvedCaseIs409() throws Exception {
		CreatedCase open = fixtures.newCase("REVIEW", 0.7);
		CreatedCase resolved = fixtures.newCase("REVIEW", 0.7);
		take(resolved.id(), analyst);
		assertThat(resolve(resolved.id(), analyst, "{\"label\":\"DISMISSED\"}").getStatus()).isEqualTo(200);

		for (UUID caseId : List.of(open.id(), resolved.id())) {
			MockHttpServletResponse response = resolve(caseId, analyst, "{\"label\":\"CONFIRMED_FRAUD\"}");

			assertThat(response.getStatus()).isEqualTo(409);
			assertThat(response.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		}
	}

	@Test
	void resolvingAnUnknownCaseIs404() throws Exception {
		MockHttpServletResponse response = resolve(UUID.randomUUID(), analyst, "{\"label\":\"DISMISSED\"}");

		assertThat(response.getStatus()).isEqualTo(404);
		assertThat(response.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
	}

	@Test
	void invalidResolveBodiesAre400() throws Exception {
		CreatedCase created = fixtures.newCase("REVIEW", 0.7);
		take(created.id(), analyst);
		List<String> bodies = List.of("{\"label\":\"MAYBE\"}", "{}",
				"{\"label\":\"DISMISSED\",\"notes\":\"" + "x".repeat(2001) + "\"}", "not json");

		for (String body : bodies) {
			MockHttpServletResponse response = resolve(created.id(), analyst, body);

			assertThat(response.getStatus()).as(body).isEqualTo(400);
			assertThat(response.getContentType()).as(body).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		}
		assertThat(fixtures.row("fraud_case", created.id()).get("status")).isEqualTo("IN_REVIEW");
	}

	private MockHttpServletResponse take(UUID caseId, TestUser user) throws Exception {
		return mvc.perform(post("/cases/{id}/take", caseId).header(HttpHeaders.AUTHORIZATION, user.authorization()))
			.andReturn()
			.getResponse();
	}

	private MockHttpServletResponse resolve(UUID caseId, TestUser user, String body) throws Exception {
		return mvc
			.perform(post("/cases/{id}/resolve", caseId).header(HttpHeaders.AUTHORIZATION, user.authorization())
				.contentType(MediaType.APPLICATION_JSON)
				.content(body))
			.andReturn()
			.getResponse();
	}

	// Asks for the biggest page: other test classes may have left cases in the queue.
	private List<String> queueIds(String query, String authorization) throws Exception {
		String separator = query.isEmpty() ? "?" : "&";
		JsonNode page = json.readTree(mvc
			.perform(get("/cases" + query + separator + "size=100").header(HttpHeaders.AUTHORIZATION, authorization))
			.andReturn()
			.getResponse()
			.getContentAsString());
		List<String> ids = new ArrayList<>();
		page.get("items").forEach(item -> ids.add(item.get("id").asString()));
		return ids;
	}

}
