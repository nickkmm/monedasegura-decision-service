package com.monedasegura.decision.cases;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.monedasegura.decision.TestcontainersConfiguration;
import com.monedasegura.decision.cases.CaseFixtures.CreatedCase;
import com.monedasegura.decision.rbac.PermissionCode;
import com.monedasegura.decision.rbac.RoleCode;
import com.monedasegura.decision.rbac.TestAuth;
import com.monedasegura.decision.rbac.UserResponse;
import com.monedasegura.decision.security.JwtTokenIssuer;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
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
class CaseDetailTests {

	private static final Instant TX_AT = CaseFixtures.NOW;

	@Autowired
	private MockMvc mvc;

	@Autowired
	private TestAuth auth;

	@Autowired
	private CaseFixtures fixtures;

	@Autowired
	private JwtTokenIssuer tokenIssuer;

	@Autowired
	private JsonMapper json;

	private String analyst;

	@BeforeEach
	void setUp() {
		analyst = auth.createUser(RoleCode.ANALYST).authorization();
	}

	@Test
	void detailCarriesTheSummaryTransactionAndTheSameDecisionAsTheTransactionDetail() throws Exception {
		CreatedCase created = fixtures.newCase("BLOCK", 0.95);

		String raw = detail(created.id(), analyst).getContentAsString();
		JsonNode detail = json.readTree(raw);
		JsonNode transactionDetail = json.readTree(mvc
			.perform(get("/transactions/{id}", created.transactionId()).header(HttpHeaders.AUTHORIZATION, analyst))
			.andReturn()
			.getResponse()
			.getContentAsString());

		assertThat(detail.propertyNames()).containsExactlyInAnyOrder("id", "status", "label", "verdict", "score",
				"degraded", "amount", "category", "customer", "assignedTo", "openedAt", "resolvedAt", "notes",
				"transaction", "decision", "recentTransactions", "recentSessionEvents");
		assertThat(detail.get("id").asString()).isEqualTo(created.id().toString());
		assertThat(detail.get("notes").isNull()).isTrue();
		assertThat(detail.get("score").asDouble()).isEqualTo(0.95);
		assertThat(detail.at("/transaction/id").asString()).isEqualTo(created.transactionId().toString());
		assertThat(detail.get("decision")).isEqualTo(transactionDetail.at("/decisions/0"));
		assertThat(detail.at("/decision/features").isEmpty()).isFalse();
		assertThat(detail.at("/decision/ruleHits")).hasSize(1);
		assertThat(detail.at("/decision/caseId").asString()).isEqualTo(created.id().toString());
		assertThat(detail.at("/customer/maskedDocument").asString()).isEqualTo("****4821");
		assertThat(raw).doesNotContain(CaseFixtures.FULL_NAME, CaseFixtures.DOCUMENT, "documentNumber");
	}

	@Test
	void recentTransactionsAreTheLastTenEarlierOnesNewestFirst() throws Exception {
		CreatedCase created = fixtures.newCase("REVIEW", 0.7);
		UUID device = fixtures.device();
		List<UUID> earlier = new ArrayList<>();
		for (int hours = 1; hours <= 12; hours++) {
			earlier.add(fixtures.transaction(created.customerId(), device, 1_000 * hours,
					TX_AT.minus(Duration.ofHours(hours))));
		}
		fixtures.transaction(created.customerId(), device, 99_000, TX_AT.plus(Duration.ofHours(1)));

		JsonNode recent = json.readTree(detail(created.id(), analyst).getContentAsString()).get("recentTransactions");

		List<String> ids = new ArrayList<>();
		recent.forEach(item -> ids.add(item.get("id").asString()));
		assertThat(ids).containsExactlyElementsOf(earlier.subList(0, 10).stream().map(UUID::toString).toList());
		for (JsonNode item : recent) {
			assertThat(Instant.parse(item.get("occurredAt").asString())).isBefore(TX_AT);
		}
	}

	@Test
	void recentSessionEventsAreTheOnesInThe24HoursBefore() throws Exception {
		CreatedCase created = fixtures.newCase("REVIEW", 0.7);
		UUID device = fixtures.device();
		for (Duration offset : List.of(Duration.ofHours(-25), Duration.ofHours(-1), Duration.ofHours(1),
				Duration.ofHours(-23))) {
			fixtures.sessionEvent(created.customerId(), device, TX_AT.plus(offset));
		}

		JsonNode events = json.readTree(detail(created.id(), analyst).getContentAsString()).get("recentSessionEvents");

		assertThat(events).hasSize(2);
		assertThat(Instant.parse(events.at("/0/occurredAt").asString())).isEqualTo(TX_AT.minus(Duration.ofHours(1)));
		assertThat(Instant.parse(events.at("/1/occurredAt").asString())).isEqualTo(TX_AT.minus(Duration.ofHours(23)));
		assertThat(events.get(0).propertyNames()).containsExactlyInAnyOrder("id", "customerId", "deviceId",
				"eventType", "ipAddress", "occurredAt");
		assertThat(events.at("/0/customerId").asString()).isEqualTo(created.customerId().toString());
		assertThat(events.at("/0/deviceId").asString()).isEqualTo(device.toString());
		assertThat(events.at("/0/eventType").asString()).isEqualTo("LOGIN_OK");
		assertThat(events.at("/0/ipAddress").asString()).isEqualTo("10.0.0.1");
	}

	@Test
	void scenarioIsShownOnlyWithDashboardRead() throws Exception {
		CreatedCase created = fixtures.newCase("BLOCK", 0.95);
		fixtures.transaction(created.customerId(), fixtures.device(), 5_000, TX_AT.minus(Duration.ofHours(2)));

		JsonNode withDashboard = json.readTree(detail(created.id(),
				token(PermissionCode.CASE_READ, PermissionCode.DASHBOARD_READ)).getContentAsString());
		MockHttpServletResponse caseReadOnly = detail(created.id(), token(PermissionCode.CASE_READ));
		JsonNode withoutDashboard = json.readTree(caseReadOnly.getContentAsString());

		assertThat(withDashboard.at("/transaction/scenario").asString()).isEqualTo("NORMAL");
		assertThat(withDashboard.at("/recentTransactions/0/scenario").asString()).isEqualTo("NORMAL");
		assertThat(caseReadOnly.getStatus()).isEqualTo(200);
		assertThat(withoutDashboard.get("transaction").has("scenario")).isFalse();
		assertThat(withoutDashboard.get("recentTransactions")).hasSize(1);
		for (JsonNode item : withoutDashboard.get("recentTransactions")) {
			assertThat(item.has("scenario")).isFalse();
		}
	}

	@Test
	void detailOfAnUnknownCaseIs404() throws Exception {
		MockHttpServletResponse response = detail(UUID.randomUUID(), analyst);

		assertThat(response.getStatus()).isEqualTo(404);
		assertThat(response.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
	}

	@Test
	void detailWithoutCaseReadIs403() throws Exception {
		CreatedCase created = fixtures.newCase("BLOCK", 0.95);

		MockHttpServletResponse response = detail(created.id(), token(PermissionCode.DASHBOARD_READ));

		assertThat(response.getStatus()).isEqualTo(403);
		assertThat(response.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
	}

	private MockHttpServletResponse detail(UUID caseId, String authorization) throws Exception {
		return mvc.perform(get("/cases/{id}", caseId).header(HttpHeaders.AUTHORIZATION, authorization))
			.andReturn()
			.getResponse();
	}

	private String token(PermissionCode... permissions) {
		return "Bearer " + tokenIssuer.issue(new UserResponse(UUID.randomUUID(), "Case Reader",
				"case-reader@example.co", true, List.of(), List.of(permissions))).value();
	}

}
