package com.monedasegura.decision.rbac;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.monedasegura.decision.TestcontainersConfiguration;
import com.monedasegura.decision.rbac.TestAuth.TestUser;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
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
@Import({ TestcontainersConfiguration.class, TestAuth.class })
class UserAdminControllerTests {

	private static final String PASSWORD = "a-strong-password";

	private static final List<String> RISK_LEAD_PERMISSIONS = List.of("CASE_READ", "CASE_RESOLVE", "DASHBOARD_READ",
			"MODEL_READ", "RULE_APPROVE", "RULE_READ", "RULE_WRITE");

	private static final List<String> AUDITOR_PERMISSIONS = List.of("CASE_READ", "DASHBOARD_READ", "MODEL_READ",
			"RULE_READ");

	private static final List<String> ANALYST_PERMISSIONS = List.of("CASE_READ", "CASE_RESOLVE", "DASHBOARD_READ",
			"MODEL_READ", "RULE_READ");

	@Autowired
	private MockMvc mvc;

	@Autowired
	private TestAuth auth;

	@Autowired
	private JsonMapper json;

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void anAdminCreatesAUserWhoCanLogIn() throws Exception {
		TestUser admin = auth.createUser(RoleCode.ADMIN);
		String email = uniqueEmail();

		MockHttpServletResponse created = createUser(admin, "New Lead", "  " + email.toUpperCase(Locale.ROOT) + " ",
				PASSWORD, List.of("RISK_LEAD", "RISK_LEAD"));

		assertThat(created.getStatus()).isEqualTo(201);
		assertThat(created.getContentType()).startsWith(MediaType.APPLICATION_JSON_VALUE);
		AuthControllerTests.assertNoSecrets(created);
		JsonNode body = json.readTree(created.getContentAsString());
		String id = body.get("id").asString();
		assertThat(UUID.fromString(id)).isNotNull();
		assertThat(body.get("fullName").asString()).isEqualTo("New Lead");
		assertThat(body.get("email").asString()).isEqualTo(email);
		assertThat(body.get("active").asBoolean()).isTrue();
		assertThat(strings(body.get("roles"))).containsExactly("RISK_LEAD");
		assertThat(strings(body.get("permissions"))).containsExactlyElementsOf(RISK_LEAD_PERMISSIONS);

		assertThat(login(email, PASSWORD).getStatus()).isEqualTo(200);

		MockHttpServletResponse listed = send(get("/api/v1/users"), admin.authorization(), null);
		assertThat(listed.getStatus()).isEqualTo(200);
		AuthControllerTests.assertNoSecrets(listed);
		JsonNode listedUser = findById(json.readTree(listed.getContentAsString()), id);
		assertThat(listedUser).isNotNull();
		assertThat(strings(listedUser.get("permissions"))).containsExactlyElementsOf(RISK_LEAD_PERMISSIONS);
	}

	@Test
	void rejectsAnEmailThatDiffersOnlyInCase() throws Exception {
		TestUser admin = auth.createUser(RoleCode.ADMIN);
		TestUser existing = auth.createUser(RoleCode.ANALYST);

		MockHttpServletResponse response = createUser(admin, "Copy", existing.email().toUpperCase(Locale.ROOT),
				PASSWORD, List.of("ANALYST"));

		assertProblem(response, 409);
	}

	@Test
	void rejectsAShortPassword() throws Exception {
		TestUser admin = auth.createUser(RoleCode.ADMIN);

		MockHttpServletResponse response = createUser(admin, "Short", uniqueEmail(), "123456789", List.of("ANALYST"));

		assertThat(errorFields(response)).contains("password");
	}

	@Test
	void rejectsAPasswordLongerThan72Bytes() throws Exception {
		TestUser admin = auth.createUser(RoleCode.ADMIN);

		// 37 two-byte characters: 37 chars but 74 bytes.
		MockHttpServletResponse response = createUser(admin, "Long", uniqueEmail(), "ñ".repeat(37),
				List.of("ANALYST"));

		assertThat(errorFields(response)).contains("password");
	}

	@Test
	void rejectsAnUnknownRoleNoRolesAndTheReservedDomain() throws Exception {
		TestUser admin = auth.createUser(RoleCode.ADMIN);

		assertThat(errorFields(createUser(admin, "Unknown", uniqueEmail(), PASSWORD, List.of("SUPERUSER"))))
			.isNotEmpty();
		assertThat(errorFields(createUser(admin, "Empty", uniqueEmail(), PASSWORD, List.of()))).contains("roles");
		assertThat(errorFields(createUser(admin, "Reserved", "someone-" + UUID.randomUUID() + "@MonedaSegura.local",
				PASSWORD, List.of("ANALYST"))))
			.contains("email");
	}

	@Test
	void rejectsAnUnknownUserAnEmptyPatchAndAMalformedId() throws Exception {
		TestUser admin = auth.createUser(RoleCode.ADMIN);
		TestUser target = auth.createUser(RoleCode.ANALYST);

		assertProblem(patchUser(admin, UUID.randomUUID().toString(), "{\"active\": false}"), 404);
		assertThat(errorFields(patchUser(admin, target.id().toString(), "{}"))).isNotEmpty();
		assertProblem(patchUser(admin, "not-a-uuid", "{\"active\": false}"), 400);
		assertThat(errorFields(patchUser(admin, target.id().toString(), "{\"roles\": []}"))).contains("roles");
	}

	@Test
	void deactivatesAUserWhoThenCannotLogIn() throws Exception {
		TestUser admin = auth.createUser(RoleCode.ADMIN);
		TestUser target = auth.createUser(RoleCode.ANALYST);
		assertThat(login(target.email(), TestAuth.PASSWORD).getStatus()).isEqualTo(200);

		MockHttpServletResponse response = patchUser(admin, target.id().toString(), "{\"active\": false}");

		assertThat(response.getStatus()).isEqualTo(200);
		AuthControllerTests.assertNoSecrets(response);
		JsonNode body = json.readTree(response.getContentAsString());
		assertThat(body.get("active").asBoolean()).isFalse();
		assertThat(strings(body.get("roles"))).containsExactly("ANALYST");
		assertThat(login(target.email(), TestAuth.PASSWORD).getStatus()).isEqualTo(401);
	}

	@Test
	void replacesTheRolesOfAUser() throws Exception {
		TestUser admin = auth.createUser(RoleCode.ADMIN);
		TestUser target = auth.createUser(RoleCode.ANALYST, RoleCode.AUDITOR);
		Timestamp auditorAssignedAt = jdbc.queryForObject(
				"SELECT ur.assigned_at FROM user_role ur JOIN role r ON r.id = ur.role_id"
						+ " WHERE ur.user_id = ? AND r.code = 'AUDITOR'",
				Timestamp.class, target.id());

		MockHttpServletResponse response = patchUser(admin, target.id().toString(), "{\"roles\": [\"AUDITOR\"]}");

		assertThat(response.getStatus()).isEqualTo(200);
		JsonNode body = json.readTree(response.getContentAsString());
		assertThat(strings(body.get("roles"))).containsExactly("AUDITOR");
		assertThat(strings(body.get("permissions"))).containsExactlyElementsOf(AUDITOR_PERMISSIONS);
		assertThat(jdbc.queryForObject("SELECT ur.assigned_at FROM user_role ur WHERE ur.user_id = ?",
				Timestamp.class, target.id()))
			.isEqualTo(auditorAssignedAt);

		MockHttpServletResponse loggedIn = login(target.email(), TestAuth.PASSWORD);
		assertThat(loggedIn.getStatus()).isEqualTo(200);
		String token = json.readTree(loggedIn.getContentAsString()).get("accessToken").asString();
		JsonNode me = json.readTree(send(get("/api/v1/me"), "Bearer " + token, null).getContentAsString());
		assertThat(strings(me.get("roles"))).containsExactly("AUDITOR");
		assertThat(strings(me.get("permissions"))).containsExactlyElementsOf(AUDITOR_PERMISSIONS);

		MockHttpServletResponse switched = patchUser(admin, target.id().toString(),
				"{\"roles\": [\"RISK_LEAD\", \"RISK_LEAD\"], \"active\": true}");
		assertThat(switched.getStatus()).isEqualTo(200);
		assertThat(strings(json.readTree(switched.getContentAsString()).get("roles"))).containsExactly("RISK_LEAD");
	}

	@Test
	void requiresTheUserAdminPermission() throws Exception {
		TestUser analyst = auth.createUser(RoleCode.ANALYST);
		TestUser target = auth.createUser(RoleCode.AUDITOR);

		assertProblem(send(get("/api/v1/users"), analyst.authorization(), null), 403);
		assertProblem(createUser(analyst, "Nope", uniqueEmail(), PASSWORD, List.of("ADMIN")), 403);
		assertProblem(patchUser(analyst, target.id().toString(), "{\"active\": false, \"roles\": [\"ADMIN\"]}"),
				403);
		assertProblem(send(get("/api/v1/roles"), analyst.authorization(), null), 403);

		assertThat(jdbc.queryForObject("SELECT active FROM app_user WHERE id = ?", Boolean.class, target.id()))
			.isTrue();
		assertThat(jdbc.queryForList(
				"SELECT r.code FROM user_role ur JOIN role r ON r.id = ur.role_id WHERE ur.user_id = ?",
				String.class, target.id()))
			.containsExactly("AUDITOR");

		assertProblem(send(get("/api/v1/users"), null, null), 401);
		assertProblem(send(get("/api/v1/roles"), null, null), 401);
	}

	@Test
	void anAdminCannotLockThemselfOut() throws Exception {
		TestUser admin = auth.createUser(RoleCode.ADMIN);

		assertProblem(patchUser(admin, admin.id().toString(), "{\"active\": false}"), 403);
		assertProblem(patchUser(admin, admin.id().toString(), "{\"roles\": [\"ANALYST\"]}"), 403);

		JsonNode me = json.readTree(send(get("/api/v1/me"), admin.authorization(), null).getContentAsString());
		assertThat(me.get("active").asBoolean()).isTrue();
		assertThat(strings(me.get("roles"))).containsExactly("ADMIN");

		MockHttpServletResponse kept = patchUser(admin, admin.id().toString(),
				"{\"roles\": [\"ADMIN\", \"ANALYST\"]}");
		assertThat(kept.getStatus()).isEqualTo(200);
		assertThat(strings(json.readTree(kept.getContentAsString()).get("roles"))).containsExactly("ADMIN",
				"ANALYST");
	}

	@Test
	void listsUsersSortedByNameWithoutSystemUsers() throws Exception {
		TestUser admin = auth.createUser(RoleCode.ADMIN);
		String suffix = UUID.randomUUID().toString().substring(0, 8);
		List<String> ids = new ArrayList<>();
		for (String name : List.of("Sort Charlie " + suffix, "Sort Alpha " + suffix, "Sort Bravo " + suffix)) {
			MockHttpServletResponse created = createUser(admin, name, uniqueEmail(), PASSWORD, List.of("AUDITOR"));
			assertThat(created.getStatus()).isEqualTo(201);
			ids.add(json.readTree(created.getContentAsString()).get("id").asString());
		}

		MockHttpServletResponse response = send(get("/api/v1/users"), admin.authorization(), null);

		assertThat(response.getStatus()).isEqualTo(200);
		JsonNode users = json.readTree(response.getContentAsString());
		assertThat(users.isArray()).isTrue();
		List<String> emails = new ArrayList<>();
		List<String> ourNames = new ArrayList<>();
		users.forEach(user -> {
			emails.add(user.get("email").asString());
			if (ids.contains(user.get("id").asString())) {
				ourNames.add(user.get("fullName").asString());
			}
		});
		assertThat(emails).isNotEmpty().noneMatch(email -> email.endsWith("@monedasegura.local"));
		assertThat(ourNames).containsExactly("Sort Alpha " + suffix, "Sort Bravo " + suffix,
				"Sort Charlie " + suffix);
		assertThat(jdbc.queryForObject("SELECT count(*) FROM app_user WHERE email LIKE '%@monedasegura.local'",
				Integer.class))
			.isPositive();
	}

	@Test
	void listsTheRoleCatalog() throws Exception {
		TestUser admin = auth.createUser(RoleCode.ADMIN);

		MockHttpServletResponse response = send(get("/api/v1/roles"), admin.authorization(), null);

		assertThat(response.getStatus()).isEqualTo(200);
		JsonNode roles = json.readTree(response.getContentAsString());
		List<String> codes = new ArrayList<>();
		roles.forEach(role -> {
			codes.add(role.get("code").asString());
			assertThat(role.get("name").asString()).isNotBlank();
		});
		assertThat(codes).containsExactly("ADMIN", "ANALYST", "AUDITOR", "DATA_SCIENTIST", "RISK_LEAD");
		assertThat(strings(roles.get(0).get("permissions"))).hasSize(10).doesNotHaveDuplicates().isSorted();
		assertThat(strings(roles.get(1).get("permissions"))).containsExactlyElementsOf(ANALYST_PERMISSIONS);
	}

	private MockHttpServletResponse createUser(TestUser caller, String fullName, String email, String password,
			List<String> roles) throws Exception {
		String body = json.writeValueAsString(new CreateUserBody(fullName, email, password, roles));
		return send(post("/api/v1/users"), caller.authorization(), body);
	}

	private MockHttpServletResponse patchUser(TestUser caller, String userId, String body) throws Exception {
		return send(patch("/api/v1/users/" + userId), caller.authorization(), body);
	}

	private MockHttpServletResponse login(String email, String password) throws Exception {
		String body = json.writeValueAsString(Map.of("email", email, "password", password));
		return send(post("/api/v1/auth/login"), null, body);
	}

	private MockHttpServletResponse send(MockHttpServletRequestBuilder request, String authorization, String body)
			throws Exception {
		request.contextPath("/api/v1");
		if (authorization != null) {
			request.header(HttpHeaders.AUTHORIZATION, authorization);
		}
		if (body != null) {
			request.contentType(MediaType.APPLICATION_JSON).content(body);
		}
		return mvc.perform(request).andReturn().getResponse();
	}

	private void assertProblem(MockHttpServletResponse response, int status) throws Exception {
		assertThat(response.getStatus()).isEqualTo(status);
		assertThat(response.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		assertThat(json.readTree(response.getContentAsString()).get("status").asInt()).isEqualTo(status);
		AuthControllerTests.assertNoSecrets(response);
	}

	/** Asserts a 400 problem+json and returns the fields of its {@code errors} array. */
	private List<String> errorFields(MockHttpServletResponse response) throws Exception {
		assertProblem(response, 400);
		JsonNode errors = json.readTree(response.getContentAsString()).get("errors");
		assertThat(errors.isArray()).isTrue();
		List<String> fields = new ArrayList<>();
		errors.forEach(error -> fields.add(error.get("field").asString()));
		return fields;
	}

	private static JsonNode findById(JsonNode users, String id) {
		for (JsonNode user : users) {
			if (user.get("id").asString().equals(id)) {
				return user;
			}
		}
		return null;
	}

	private static String uniqueEmail() {
		return "admin-test-" + UUID.randomUUID() + "@example.co";
	}

	private static List<String> strings(JsonNode array) {
		List<String> values = new ArrayList<>();
		array.forEach(value -> values.add(value.asString()));
		return values;
	}

	private record CreateUserBody(String fullName, String email, String password, List<String> roles) {
	}

}
