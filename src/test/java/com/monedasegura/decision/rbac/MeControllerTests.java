package com.monedasegura.decision.rbac;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.monedasegura.decision.TestcontainersConfiguration;
import com.monedasegura.decision.rbac.TestAuth.TestUser;
import com.monedasegura.decision.web.TestSupportController;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, TestAuth.class, TestSupportController.class })
class MeControllerTests {

	private static final List<String> RISK_LEAD_PERMISSIONS = List.of("CASE_READ", "CASE_RESOLVE", "DASHBOARD_READ",
			"MODEL_READ", "RULE_APPROVE", "RULE_READ", "RULE_WRITE");

	@Autowired
	private MockMvc mvc;

	@Autowired
	private TestAuth auth;

	@Autowired
	private JsonMapper json;

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void returnsTheCurrentUser() throws Exception {
		TestUser user = auth.createUser(RoleCode.RISK_LEAD);

		MockHttpServletResponse response = me(user.authorization());

		assertThat(response.getStatus()).isEqualTo(200);
		assertThat(response.getContentType()).startsWith(MediaType.APPLICATION_JSON_VALUE);
		AuthControllerTests.assertNoSecrets(response);
		JsonNode body = json.readTree(response.getContentAsString());
		assertThat(body.get("id").asString()).isEqualTo(user.id().toString());
		assertThat(body.get("fullName").asString()).isEqualTo("Test User");
		assertThat(body.get("email").asString()).isEqualTo(user.email());
		assertThat(body.get("active").asBoolean()).isTrue();
		assertThat(strings(body.get("roles"))).containsExactly("RISK_LEAD");
		assertThat(strings(body.get("permissions"))).containsExactlyElementsOf(RISK_LEAD_PERMISSIONS);
	}

	@Test
	void rejectsAMissingToken() throws Exception {
		assertUnauthorized(me(null));
	}

	@Test
	void rejectsATamperedToken() throws Exception {
		String authorization = auth.createUser(RoleCode.ANALYST).authorization();
		int index = authorization.lastIndexOf('.') + 5;
		char changed = (authorization.charAt(index) == 'A') ? 'B' : 'A';
		String tampered = authorization.substring(0, index) + changed + authorization.substring(index + 1);

		assertUnauthorized(me(tampered));
	}

	@Test
	void rejectsAnExpiredToken() throws Exception {
		TestUser user = auth.createUser(RoleCode.ANALYST);
		Instant issuedAt = Instant.now().minus(Duration.ofHours(9)).truncatedTo(ChronoUnit.SECONDS);
		String expired = auth.bearer(user.id(), issuedAt, issuedAt.plus(Duration.ofHours(8)));

		assertUnauthorized(me(expired));
	}

	@Test
	void rejectsATokenWhoseUserNoLongerExists() throws Exception {
		TestUser user = auth.createUser(RoleCode.ANALYST);
		jdbc.update("DELETE FROM user_role WHERE user_id = ?", user.id());
		jdbc.update("DELETE FROM app_user WHERE id = ?", user.id());

		assertUnauthorized(me(user.authorization()));
	}

	private MockHttpServletResponse me(String authorization) throws Exception {
		MockHttpServletRequestBuilder request = get("/api/v1/me").contextPath("/api/v1");
		if (authorization != null) {
			request.header(HttpHeaders.AUTHORIZATION, authorization);
		}
		return mvc.perform(request).andReturn().getResponse();
	}

	private void assertUnauthorized(MockHttpServletResponse response) throws Exception {
		assertThat(response.getStatus()).isEqualTo(401);
		assertThat(response.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		assertThat(json.readTree(response.getContentAsString()).get("status").asInt()).isEqualTo(401);
		AuthControllerTests.assertNoSecrets(response);
	}

	private static List<String> strings(JsonNode array) {
		List<String> values = new ArrayList<>();
		array.forEach(value -> values.add(value.asString()));
		return values;
	}

}
