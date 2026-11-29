package com.monedasegura.decision.feature;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.monedasegura.decision.customer.Customer;
import com.monedasegura.decision.customer.CustomerRepository;
import com.monedasegura.decision.rbac.RoleCode;
import com.monedasegura.decision.rbac.TestAuth;
import com.monedasegura.decision.scoring.ScoringStub;
import com.monedasegura.decision.transaction.TransactionType;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Writes facts through the real endpoints, so they reach Redis through the post-commit listeners, as in production.
 */
@TestComponent
class FeatureStoreFixtures {

	static final double CALI_LAT = 3.4516;
	static final double CALI_LON = -76.5320;
	static final double BOGOTA_LAT = 4.7110;
	static final double BOGOTA_LON = -74.0721;
	static final double MEDELLIN_LAT = 6.2442;
	static final double MEDELLIN_LON = -75.5812;

	/** A scoring-service that answers 404 to everything: decisions are rules-only, features are still computed. */
	private static final ScoringStub SCORING = new ScoringStub().start();

	private final MockMvc mvc;

	private final JsonMapper json;

	private final CustomerRepository customers;

	private final JdbcClient jdbc;

	private final TestAuth auth;

	private String admin;

	FeatureStoreFixtures(MockMvc mvc, JsonMapper json, CustomerRepository customers, JdbcClient jdbc, TestAuth auth) {
		this.mvc = mvc;
		this.json = json;
		this.customers = customers;
		this.jdbc = jdbc;
		this.auth = auth;
	}

	static void scoring(DynamicPropertyRegistry registry) {
		registry.add("scoring.base-url", SCORING::baseUrl);
	}

	/** Postgres keeps microseconds. */
	static Instant micros(Instant instant) {
		return instant.truncatedTo(ChronoUnit.MICROS);
	}

	UUID customer() {
		Customer customer = new Customer();
		customer.setFullName("Feature Store Customer");
		customer.setDocumentNumber("1144094821");
		customer.setCountry("CO");
		customer.setHomeCity("Cali");
		customer.setHomeLatitude(CALI_LAT);
		customer.setHomeLongitude(CALI_LON);
		customers.save(customer);
		jdbc.sql("UPDATE customer SET created_at = ? WHERE id = ?")
			.param(Instant.parse("2025-01-01T00:00:00Z").atOffset(ZoneOffset.UTC))
			.param(customer.getId())
			.update();
		return customer.getId();
	}

	static Map<String, Object> transaction(UUID customerId, TransactionType type, long amount, String counterparty,
			double latitude, double longitude, Instant occurredAt) {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("customerId", customerId.toString());
		body.put("deviceFingerprint", "fp-" + customerId);
		body.put("type", type.name());
		body.put("category", "shopping_net");
		body.put("amount", amount);
		body.put("latitude", latitude);
		body.put("longitude", longitude);
		if (counterparty != null) {
			body.put("counterparty", counterparty);
		}
		if (occurredAt != null) {
			body.put("occurredAt", occurredAt.toString());
		}
		return body;
	}

	/** POSTs a transaction and returns the response body; it must be 201. */
	JsonNode submit(Map<String, Object> body) throws Exception {
		MockHttpServletResponse response = submit(UUID.randomUUID().toString(), body);
		assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(201);
		return json.readTree(response.getContentAsString());
	}

	MockHttpServletResponse submit(String idempotencyKey, Map<String, Object> body) throws Exception {
		return mvc
			.perform(post("/api/v1/transactions").contextPath("/api/v1")
				.header(HttpHeaders.AUTHORIZATION, admin())
				.header("Idempotency-Key", idempotencyKey)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json.writeValueAsString(body)))
			.andReturn()
			.getResponse();
	}

	/** POSTs a session event; it must be 201. */
	void sessionEvent(UUID customerId, String eventType, Instant occurredAt) throws Exception {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("customerId", customerId.toString());
		body.put("deviceFingerprint", "fp-" + customerId);
		body.put("eventType", eventType);
		body.put("occurredAt", occurredAt.toString());
		MockHttpServletResponse response = mvc
			.perform(post("/api/v1/session-events").contextPath("/api/v1")
				.header(HttpHeaders.AUTHORIZATION, admin())
				.header("Idempotency-Key", UUID.randomUUID().toString())
				.contentType(MediaType.APPLICATION_JSON)
				.content(json.writeValueAsString(body)))
			.andReturn()
			.getResponse();
		assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(201);
	}

	static FeatureInput input(UUID customerId, TransactionType type, long amount, String counterparty,
			double latitude, double longitude, Instant occurredAt, UUID excludeTransactionId) {
		return new FeatureInput(customerId, null, type, "shopping_net", BigDecimal.valueOf(amount), latitude, longitude,
				counterparty, occurredAt, excludeTransactionId);
	}

	/** The nine recent-activity features of a {@code POST /transactions} response, in {@link RecentActivity} form. */
	static RecentActivity recentActivity(JsonNode response) {
		JsonNode features = response.at("/decision/features");
		return new RecentActivity(features.get(FeatureCatalog.TX_COUNT_5M).asInt(),
				features.get(FeatureCatalog.TX_COUNT_1H).asInt(),
				features.get(FeatureCatalog.SAME_AMOUNT_COUNTERPARTY_10M).asInt(),
				features.get(FeatureCatalog.SPEND_24H).asDouble(), features.get(FeatureCatalog.MINUTES_SINCE_PREV).asDouble(),
				features.get(FeatureCatalog.KM_FROM_PREV).asDouble(),
				features.get(FeatureCatalog.IMPLIED_SPEED_KMH).asDouble(),
				features.get(FeatureCatalog.FAILED_LOGINS_1H).asInt(),
				features.get(FeatureCatalog.PASSWORD_CHANGED_24H).asBoolean());
	}

	private String admin() {
		if (admin == null) {
			admin = auth.createUser(RoleCode.ADMIN).authorization();
		}
		return admin;
	}

}
