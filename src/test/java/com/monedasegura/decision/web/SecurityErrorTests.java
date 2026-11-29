package com.monedasegura.decision.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.monedasegura.decision.TestcontainersConfiguration;
import com.monedasegura.decision.rbac.RoleCode;
import com.monedasegura.decision.rbac.TestAuth;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, TestAuth.class, TestSupportController.class })
class SecurityErrorTests {

	@Autowired
	private MockMvc mvc;

	@Autowired
	private TestAuth auth;

	@Autowired
	private JsonMapper json;

	@Test
	void deniesAUserWithoutThePermission() throws Exception {
		MockHttpServletResponse response = userAdmin(auth.createUser(RoleCode.AUDITOR).authorization());

		assertThat(response.getStatus()).isEqualTo(403);
		assertThat(response.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		assertThat(json.readTree(response.getContentAsString()).get("status").asInt()).isEqualTo(403);
	}

	@Test
	void allowsAUserWithThePermission() throws Exception {
		MockHttpServletResponse response = userAdmin(auth.createUser(RoleCode.ADMIN).authorization());

		assertThat(response.getStatus()).isEqualTo(200);
	}

	private MockHttpServletResponse userAdmin(String authorization) throws Exception {
		return mvc
			.perform(get("/api/v1/test-support/user-admin").contextPath("/api/v1")
				.header(HttpHeaders.AUTHORIZATION, authorization))
			.andReturn()
			.getResponse();
	}

}
