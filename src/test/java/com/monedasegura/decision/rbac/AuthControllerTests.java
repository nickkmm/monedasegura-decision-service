package com.monedasegura.decision.rbac;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.monedasegura.decision.TestcontainersConfiguration;
import com.monedasegura.decision.rbac.TestAuth.TestUser;
import com.monedasegura.decision.web.TestSupportController;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, TestAuth.class, TestSupportController.class })
class AuthControllerTests {

	private static final List<String> ANALYST_PERMISSIONS = List.of("CASE_READ", "CASE_RESOLVE", "DASHBOARD_READ",
			"MODEL_READ", "RULE_READ");

	@Autowired
	private MockMvc mvc;

	@Autowired
	private TestAuth auth;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Autowired
	private JsonMapper json;

	@Test
	void logsInWithCorrectCredentials() throws Exception {
		TestUser user = auth.createUser(RoleCode.ANALYST);

		MockHttpServletResponse response = login(user.email(), TestAuth.PASSWORD);

		assertThat(response.getStatus()).isEqualTo(200);
		assertThat(response.getContentType()).startsWith(MediaType.APPLICATION_JSON_VALUE);
		JsonNode body = json.readTree(response.getContentAsString());
		assertThat(body.get("tokenType").asString()).isEqualTo("Bearer");
		assertThat(body.get("user").get("id").asString()).isEqualTo(user.id().toString());
		assertThat(body.get("user").get("email").asString()).isEqualTo(user.email());
		assertThat(body.get("user").get("active").asBoolean()).isTrue();
		assertThat(strings(body.get("user").get("roles"))).containsExactly("ANALYST");
		assertThat(strings(body.get("user").get("permissions"))).containsExactlyElementsOf(ANALYST_PERMISSIONS);
		assertNoSecrets(response);

		Jwt jwt = jwtDecoder.decode(body.get("accessToken").asString());
		assertThat(jwt.getSubject()).isEqualTo(user.id().toString());
		assertThat(jwt.getHeaders()).containsEntry("alg", "HS256");
		assertThat(jwt.getClaimAsString("email")).isEqualTo(user.email());
		assertThat(jwt.getClaimAsString("name")).isEqualTo("Test User");
		assertThat(jwt.getClaimAsStringList("roles")).containsExactly("ANALYST");
		assertThat(jwt.getClaimAsStringList("permissions")).containsExactlyElementsOf(ANALYST_PERMISSIONS);

		Instant expected = Instant.now().plus(Duration.ofHours(8));
		Instant expiresAt = Instant.parse(body.get("expiresAt").asString());
		assertThat(expiresAt).isBetween(expected.minus(Duration.ofMinutes(1)), expected.plus(Duration.ofMinutes(1)));
		assertThat(jwt.getExpiresAt()).isEqualTo(expiresAt);
	}

	@Test
	void logsInWithAMixedCaseEmailAndSurroundingSpaces() throws Exception {
		String suffix = UUID.randomUUID().toString().substring(0, 8);
		auth.createUser("camilo.x" + suffix + "@example.co", true, RoleCode.ANALYST);

		MockHttpServletResponse response = login("  Camilo.X" + suffix + "@Example.CO ", TestAuth.PASSWORD);

		assertThat(response.getStatus()).isEqualTo(200);
	}

	@Test
	void rejectsWrongPasswordUnknownEmailAndInactiveUserTheSameWay() throws Exception {
		TestUser active = auth.createUser(RoleCode.ANALYST);
		TestUser inactive = auth.createUser("inactive-" + UUID.randomUUID() + "@example.co", false,
				RoleCode.ANALYST);

		List<MockHttpServletResponse> responses = List.of(login(active.email(), "wrong-password"),
				login("nobody-" + UUID.randomUUID() + "@example.co", TestAuth.PASSWORD),
				login(inactive.email(), TestAuth.PASSWORD));

		List<JsonNode> bodies = new ArrayList<>();
		for (MockHttpServletResponse response : responses) {
			assertThat(response.getStatus()).isEqualTo(401);
			assertThat(response.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
			assertNoSecrets(response);
			JsonNode body = json.readTree(response.getContentAsString());
			assertThat(body.get("status").asInt()).isEqualTo(401);
			bodies.add(body);
		}
		assertThat(bodies).extracting(body -> body.get("title").asString()).containsOnly("Unauthorized");
		assertThat(bodies).extracting(body -> body.get("detail").asString())
			.containsOnly("Invalid email or password");
	}

	@Test
	void rejectsAnEmptyBodyWithFieldErrors() throws Exception {
		MockHttpServletResponse response = postLogin("{}");

		assertThat(response.getStatus()).isEqualTo(400);
		assertThat(response.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		JsonNode errors = json.readTree(response.getContentAsString()).get("errors");
		assertThat(errors.isArray()).isTrue();
		List<String> fields = new ArrayList<>();
		errors.forEach(error -> {
			assertThat(error.get("message").asString()).isNotBlank();
			fields.add(error.get("field").asString());
		});
		assertThat(fields).contains("email", "password");
	}

	@Test
	void rejectsAMalformedBodyWithAnError() throws Exception {
		MockHttpServletResponse response = postLogin("{\"email\": ");

		assertThat(response.getStatus()).isEqualTo(400);
		assertThat(response.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		JsonNode errors = json.readTree(response.getContentAsString()).get("errors");
		assertThat(errors.isArray()).isTrue();
		assertThat(errors.size()).isPositive();
		assertThat(errors.get(0).get("field").asString()).isEqualTo("body");
		assertThat(errors.get(0).get("message").asString()).isNotBlank();
	}

	private MockHttpServletResponse login(String email, String password) throws Exception {
		return postLogin(json.writeValueAsString(new LoginRequestBody(email, password)));
	}

	private MockHttpServletResponse postLogin(String body) throws Exception {
		return mvc.perform(post("/api/v1/auth/login").contextPath("/api/v1")
			.contentType(MediaType.APPLICATION_JSON).content(body))
			.andReturn()
			.getResponse();
	}

	static void assertNoSecrets(MockHttpServletResponse response) throws Exception {
		assertThat(response.getContentAsString()).doesNotContain("passwordHash").doesNotContain("$2");
	}

	private static List<String> strings(JsonNode array) {
		List<String> values = new ArrayList<>();
		array.forEach(value -> values.add(value.asString()));
		return values;
	}

	private record LoginRequestBody(String email, String password) {
	}

}
