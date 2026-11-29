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
class CaseQueueTests {

	@Autowired
	private MockMvc mvc;

	@Autowired
	private TestAuth auth;

	@Autowired
	private CaseFixtures fixtures;

	@Autowired
	private JsonMapper json;

	private TestUser analyst;

	private CreatedCase block92;

	private CreatedCase review71;

	private CreatedCase reviewDegraded;

	private CreatedCase block97;

	@BeforeEach
	void setUp() {
		// The queue assertions see every case in the database: start each test from none.
		fixtures.deleteAllCases();
		analyst = auth.createUser(RoleCode.ANALYST);
		block92 = fixtures.newCase("BLOCK", 0.92);
		review71 = fixtures.newCase("REVIEW", 0.71);
		reviewDegraded = fixtures.newCase("REVIEW", null);
		block97 = fixtures.newCase("BLOCK", 0.97);
	}

	@Test
	void queueIsOrderedByVerdictThenScoreWithUnscoredLast() throws Exception {
		JsonNode page = json.readTree(list("", analyst.authorization()).getContentAsString());

		assertThat(ids(page)).containsExactly(block97.id().toString(), block92.id().toString(),
				review71.id().toString(), reviewDegraded.id().toString());
		JsonNode degraded = page.at("/items/3");
		assertThat(degraded.has("score")).isTrue();
		assertThat(degraded.get("score").isNull()).isTrue();
		assertThat(degraded.get("degraded").asBoolean()).isTrue();
		assertThat(page.at("/items/0/score").asDouble()).isEqualTo(0.97);
		assertThat(page.at("/items/0/verdict").asString()).isEqualTo("BLOCK");
		assertThat(page.at("/items/0/amount").asLong()).isEqualTo(250_000);
		assertThat(page.at("/items/0/category").asString()).isEqualTo("shopping_net");
		assertThat(page.at("/items/0/status").asString()).isEqualTo("OPEN");
		assertThat(page.get("items").get(0).propertyNames()).containsExactlyInAnyOrder("id", "status", "label",
				"verdict", "score", "degraded", "amount", "category", "customer", "assignedTo", "openedAt",
				"resolvedAt");
		assertThat(page.at("/items/0/label").isNull()).isTrue();
		assertThat(page.at("/items/0/resolvedAt").isNull()).isTrue();
	}

	@Test
	void verdictFilterReturnsOnlyThatVerdict() throws Exception {
		JsonNode page = json.readTree(list("?verdict=BLOCK", analyst.authorization()).getContentAsString());

		assertThat(ids(page)).containsExactly(block97.id().toString(), block92.id().toString());
		assertThat(page.get("total").asLong()).isEqualTo(2);
	}

	@Test
	void assignedToMeReturnsOnlyTheCallersCases() throws Exception {
		TestUser other = auth.createUser(RoleCode.ANALYST);
		CreatedCase mine = fixtures.newCase("REVIEW", 0.65, "IN_REVIEW", analyst.id(), CaseFixtures.NOW);
		fixtures.newCase("REVIEW", 0.66, "IN_REVIEW", other.id(), CaseFixtures.NOW);

		JsonNode page = json.readTree(list("?assignedToMe=true", analyst.authorization()).getContentAsString());

		assertThat(ids(page)).containsExactly(mine.id().toString());
		assertThat(page.at("/items/0/assignedTo/id").asString()).isEqualTo(analyst.id().toString());
		assertThat(page.at("/items/0/assignedTo/fullName").asString()).isEqualTo("Test User");
		assertThat(page.at("/items/0/assignedTo").propertyNames()).containsExactlyInAnyOrder("id", "fullName");
	}

	@Test
	void statusFilterAndDefaultStatuses() throws Exception {
		CreatedCase resolved = fixtures.newCase("BLOCK", 0.99, "RESOLVED", analyst.id(), CaseFixtures.NOW);
		CreatedCase inReview = fixtures.newCase("REVIEW", 0.60, "IN_REVIEW", analyst.id(), CaseFixtures.NOW);

		JsonNode onlyResolved = json.readTree(list("?status=RESOLVED", analyst.authorization()).getContentAsString());
		JsonNode byDefault = json.readTree(list("", analyst.authorization()).getContentAsString());
		JsonNode both = json
			.readTree(list("?status=OPEN,RESOLVED&verdict=BLOCK", analyst.authorization()).getContentAsString());

		assertThat(ids(onlyResolved)).containsExactly(resolved.id().toString());
		assertThat(ids(byDefault)).hasSize(5).contains(inReview.id().toString()).doesNotContain(resolved.id().toString());
		assertThat(ids(both)).containsExactly(resolved.id().toString(), block97.id().toString(),
				block92.id().toString());
	}

	@Test
	void pagesAreCutInTheDatabase() throws Exception {
		JsonNode page = json.readTree(list("?page=1&size=2", analyst.authorization()).getContentAsString());

		assertThat(page.get("page").asInt()).isEqualTo(1);
		assertThat(page.get("size").asInt()).isEqualTo(2);
		assertThat(page.get("total").asLong()).isEqualTo(4);
		assertThat(ids(page)).containsExactly(review71.id().toString(), reviewDegraded.id().toString());
	}

	@Test
	void invalidParametersAre400() throws Exception {
		for (String query : List.of("?size=101", "?verdict=FOO", "?status=OPEN,FOO", "?page=-1")) {
			MockHttpServletResponse response = list(query, analyst.authorization());

			assertThat(response.getStatus()).as(query).isEqualTo(400);
			assertThat(response.getContentType()).as(query).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		}
	}

	@Test
	void customerIsMaskedInEveryItem() throws Exception {
		String raw = list("", analyst.authorization()).getContentAsString();
		JsonNode page = json.readTree(raw);

		assertThat(page.get("items")).hasSize(4);
		for (JsonNode item : page.get("items")) {
			assertThat(item.at("/customer/maskedName").asString()).isEqualTo("María F*** G***");
			assertThat(item.at("/customer/maskedDocument").asString()).isEqualTo("****4821");
			assertThat(item.get("customer").propertyNames()).containsExactlyInAnyOrder("id", "maskedName",
					"maskedDocument", "homeCity", "createdAt");
			assertThat(item.has("assignedTo")).isTrue();
			assertThat(item.get("assignedTo").isNull()).isTrue();
		}
		assertThat(raw).doesNotContain(CaseFixtures.FULL_NAME, CaseFixtures.DOCUMENT, "Fernanda", "Gómez",
				"documentNumber");
	}

	@Test
	void auditorReadsButCannotTakeOrResolve() throws Exception {
		String auditor = auth.createUser(RoleCode.AUDITOR).authorization();

		assertThat(list("", auditor).getStatus()).isEqualTo(200);
		assertThat(mvc.perform(get("/cases/{id}", block97.id()).header(HttpHeaders.AUTHORIZATION, auditor))
			.andReturn()
			.getResponse()
			.getStatus()).isEqualTo(200);
		MockHttpServletResponse take = mvc
			.perform(post("/cases/{id}/take", block97.id()).header(HttpHeaders.AUTHORIZATION, auditor))
			.andReturn()
			.getResponse();
		MockHttpServletResponse resolve = mvc
			.perform(post("/cases/{id}/resolve", block97.id()).header(HttpHeaders.AUTHORIZATION, auditor)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"label\":\"DISMISSED\"}"))
			.andReturn()
			.getResponse();

		for (MockHttpServletResponse response : List.of(take, resolve)) {
			assertThat(response.getStatus()).isEqualTo(403);
			assertThat(response.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		}
	}

	@Test
	void withoutATokenEveryOperationIs401() throws Exception {
		List<MockHttpServletResponse> responses = List.of(mvc.perform(get("/cases")).andReturn().getResponse(),
				mvc.perform(get("/cases/{id}", block97.id())).andReturn().getResponse(),
				mvc.perform(post("/cases/{id}/take", block97.id())).andReturn().getResponse(),
				mvc.perform(post("/cases/{id}/resolve", block97.id()).contentType(MediaType.APPLICATION_JSON)
					.content("{\"label\":\"DISMISSED\"}")).andReturn().getResponse());

		for (MockHttpServletResponse response : responses) {
			assertThat(response.getStatus()).isEqualTo(401);
		}
	}

	private MockHttpServletResponse list(String query, String authorization) throws Exception {
		return mvc.perform(get("/cases" + query).header(HttpHeaders.AUTHORIZATION, authorization))
			.andReturn()
			.getResponse();
	}

	private static List<String> ids(JsonNode page) {
		List<String> ids = new ArrayList<>();
		page.get("items").forEach(item -> ids.add(item.get("id").asString()));
		return ids;
	}

}
