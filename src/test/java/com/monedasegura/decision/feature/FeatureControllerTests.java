package com.monedasegura.decision.feature;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.monedasegura.decision.TestcontainersConfiguration;
import com.monedasegura.decision.rbac.RoleCode;
import com.monedasegura.decision.rbac.TestAuth;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, TestAuth.class })
class FeatureControllerTests {

	private static final List<String> NAMES = List.of("amount", "amount_vs_avg_30d", "spend_24h", "tx_count_5m",
			"tx_count_1h", "same_amount_counterparty_10m", "minutes_since_prev", "km_from_home", "km_from_prev",
			"implied_speed_kmh", "hour_of_day", "is_night", "category", "is_new_device", "device_age_days",
			"customers_on_device", "failed_logins_1h", "password_changed_24h", "account_age_days", "score");

	private static final List<String> CATEGORIES = List.of("entertainment", "food_dining", "gas_transport",
			"grocery_net", "grocery_pos", "health_fitness", "home", "kids_pets", "misc_net", "misc_pos",
			"personal_care", "shopping_net", "shopping_pos", "travel", "unknown");

	private static final List<String> TYPES = List.of("number", "integer", "boolean", "string");

	@Autowired
	private MockMvc mvc;

	@Autowired
	private TestAuth auth;

	@Autowired
	private JsonMapper json;

	@Test
	void listsTheCatalogInOrder() throws Exception {
		MockHttpServletResponse response = features(auth.createUser(RoleCode.ANALYST).authorization());

		assertThat(response.getStatus()).isEqualTo(200);
		assertThat(response.getContentType()).startsWith(MediaType.APPLICATION_JSON_VALUE);
		JsonNode body = json.readTree(response.getContentAsString());
		assertThat(body.isArray()).isTrue();
		assertThat(body.size()).isEqualTo(20);
		List<String> names = new ArrayList<>();
		body.forEach(entry -> names.add(entry.get("name").asString()));
		assertThat(names).containsExactlyElementsOf(NAMES);
	}

	@Test
	void listsTheCategoryValues() throws Exception {
		JsonNode category = entry(catalog(), "category");

		assertThat(category.get("type").asString()).isEqualTo("string");
		assertThat(strings(category.get("allowedValues"))).containsExactlyElementsOf(CATEGORIES);
	}

	@Test
	void matchesTheFeatureDefinitionShape() throws Exception {
		JsonNode body = catalog();

		body.forEach(entry -> {
			String name = entry.get("name").asString();
			assertThat(name).isNotEmpty();
			assertThat(entry.get("type").asString()).isIn(TYPES);
			assertThat(entry.get("description").asString()).isNotEmpty();
			assertThat(entry.has("allowedValues")).as(name).isEqualTo(name.equals("category"));
			assertThat(entry.has("defaultValue")).as(name).isFalse();
			assertThat(entry.has("default")).as(name).isFalse();
		});
		assertThat(entry(body, "score").get("type").asString()).isEqualTo("number");
	}

	@Test
	void deniesAUserWithoutRuleRead() throws Exception {
		MockHttpServletResponse response = features(auth.createUser().authorization());

		assertThat(response.getStatus()).isEqualTo(403);
		assertThat(response.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		assertThat(json.readTree(response.getContentAsString()).get("status").asInt()).isEqualTo(403);
	}

	@Test
	void rejectsAMissingToken() throws Exception {
		MockHttpServletResponse response = features(null);

		assertThat(response.getStatus()).isEqualTo(401);
		assertThat(response.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		assertThat(json.readTree(response.getContentAsString()).get("status").asInt()).isEqualTo(401);
	}

	private JsonNode catalog() throws Exception {
		MockHttpServletResponse response = features(auth.createUser(RoleCode.ANALYST).authorization());
		assertThat(response.getStatus()).isEqualTo(200);
		return json.readTree(response.getContentAsString());
	}

	private MockHttpServletResponse features(String authorization) throws Exception {
		MockHttpServletRequestBuilder request = get("/api/v1/features").contextPath("/api/v1");
		if (authorization != null) {
			request.header(HttpHeaders.AUTHORIZATION, authorization);
		}
		return mvc.perform(request).andReturn().getResponse();
	}

	private static JsonNode entry(JsonNode catalog, String name) {
		for (JsonNode entry : catalog) {
			if (entry.get("name").asString().equals(name)) {
				return entry;
			}
		}
		throw new AssertionError("No feature named " + name);
	}

	private static List<String> strings(JsonNode array) {
		List<String> values = new ArrayList<>();
		array.forEach(value -> values.add(value.asString()));
		return values;
	}

}
