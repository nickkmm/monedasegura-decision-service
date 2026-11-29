package com.monedasegura.decision.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.monedasegura.decision.TestcontainersConfiguration;
import com.monedasegura.decision.rbac.RoleCode;
import com.monedasegura.decision.rbac.TestAuth;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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
@Import({ TestcontainersConfiguration.class, TestAuth.class, TestSupportController.class })
class ErrorHandlingTests {

	@Autowired
	private MockMvc mvc;

	@Autowired
	private TestAuth auth;

	@Autowired
	private JsonMapper json;

	private String authorization;

	@BeforeEach
	void createUser() {
		authorization = auth.createUser(RoleCode.ANALYST).authorization();
	}

	@ParameterizedTest
	@CsvSource({ "not-found, 404", "conflict, 409", "business-forbidden, 403", "idempotency-key-reused, 422" })
	void mapsTheWebExceptions(String path, int status) throws Exception {
		MockHttpServletResponse response = call("/test-support/" + path);

		assertThat(response.getStatus()).isEqualTo(status);
		assertThat(response.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		JsonNode body = json.readTree(response.getContentAsString());
		assertThat(body.get("status").asInt()).isEqualTo(status);
		assertThat(body.get("detail").asString()).isNotBlank();
	}

	@ParameterizedTest
	@CsvSource({ "size=0, size", "size=101, size", "page=-1, page" })
	void rejectsPagingOutOfRange(String query, String field) throws Exception {
		MockHttpServletResponse response = call("/test-support/page?" + query);

		assertThat(response.getStatus()).isEqualTo(400);
		assertThat(response.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		List<String> fields = new ArrayList<>();
		json.readTree(response.getContentAsString()).get("errors").forEach(error -> {
			assertThat(error.get("message").asString()).isNotBlank();
			fields.add(error.get("field").asString());
		});
		assertThat(fields).containsExactly(field);
	}

	@Test
	void defaultsThePaging() throws Exception {
		MockHttpServletResponse response = call("/test-support/page");

		assertThat(response.getStatus()).isEqualTo(200);
		JsonNode body = json.readTree(response.getContentAsString());
		assertThat(body.propertyNames()).containsExactlyInAnyOrder("page", "size", "total", "items");
		assertThat(body.get("page").asInt()).isZero();
		assertThat(body.get("size").asInt()).isEqualTo(20);
	}

	private MockHttpServletResponse call(String path) throws Exception {
		return mvc
			.perform(get("/api/v1" + path).contextPath("/api/v1").header(HttpHeaders.AUTHORIZATION, authorization))
			.andReturn()
			.getResponse();
	}

}
