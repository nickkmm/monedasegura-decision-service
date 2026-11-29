package com.monedasegura.decision.feature;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class FeatureCatalogTests {

	private final JsonMapper jsonMapper = JsonMapper.builder().build();

	@Test
	void vectorHasTheNineteenFeaturesInCatalogOrder() {
		assertThat(FeatureCatalog.vector()).extracting(FeatureDefinition::name)
			.containsExactly("amount", "amount_vs_avg_30d", "spend_24h", "tx_count_5m", "tx_count_1h",
					"same_amount_counterparty_10m", "minutes_since_prev", "km_from_home", "km_from_prev",
					"implied_speed_kmh", "hour_of_day", "is_night", "category", "is_new_device", "device_age_days",
					"customers_on_device", "failed_logins_1h", "password_changed_24h", "account_age_days");
	}

	@Test
	void fullCatalogEndsWithScore() {
		assertThat(FeatureCatalog.all()).hasSize(20);
		assertThat(FeatureCatalog.all().subList(0, 19)).isEqualTo(FeatureCatalog.vector());
		FeatureDefinition score = FeatureCatalog.all().get(19);
		assertThat(score.name()).isEqualTo("score");
		assertThat(score.type()).isEqualTo(FeatureType.NUMBER);
		assertThat(FeatureCatalog.vectorNames()).doesNotContain("score");
	}

	@Test
	void onlyCategoryHasAllowedValues() {
		assertThat(definition("category").allowedValues()).containsExactly("entertainment", "food_dining",
				"gas_transport", "grocery_net", "grocery_pos", "health_fitness", "home", "kids_pets", "misc_net",
				"misc_pos", "personal_care", "shopping_net", "shopping_pos", "travel", "unknown");
		assertThat(FeatureCatalog.all()).filteredOn(definition -> !definition.name().equals("category"))
			.allSatisfy(definition -> assertThat(definition.allowedValues()).isNull());
	}

	@Test
	void typesAndDefaultsMatchTheCatalog() {
		assertThat(definition("tx_count_5m").defaultValue()).isEqualTo(0);
		assertThat(definition("customers_on_device").defaultValue()).isEqualTo(1);
		assertThat(definition("minutes_since_prev").defaultValue()).isEqualTo(10080.0);
		assertThat(definition("amount_vs_avg_30d").defaultValue()).isEqualTo(1.0);
		assertThat(definition("spend_24h").defaultValue()).isEqualTo(0.0);
		assertThat(definition("is_new_device").defaultValue()).isEqualTo(true);
		assertThat(definition("password_changed_24h").defaultValue()).isEqualTo(false);
		assertThat(definition("category").defaultValue()).isEqualTo("unknown");
		assertThat(FeatureCatalog.vector())
			.filteredOn(definition -> definition.defaultValue() == null)
			.extracting(FeatureDefinition::name)
			.containsExactly("amount", "hour_of_day", "is_night", "account_age_days");
		assertThat(FeatureCatalog.vector()).filteredOn(definition -> definition.defaultValue() != null)
			.allSatisfy(definition -> assertThat(definition.defaultValue()).isInstanceOf(switch (definition.type()) {
				case NUMBER -> Double.class;
				case INTEGER -> Integer.class;
				case BOOLEAN -> Boolean.class;
				case STRING -> String.class;
			}));
	}

	@Test
	void vectorSerializesToTheFlatFeaturesObject() {
		String json = jsonMapper.writeValueAsString(FeatureVector.of(sampleValues()));

		assertThat(json).isEqualTo("{\"amount\":50000.0,\"amount_vs_avg_30d\":0.625,\"spend_24h\":200000.0,"
				+ "\"tx_count_5m\":3,\"tx_count_1h\":4,\"same_amount_counterparty_10m\":1,"
				+ "\"minutes_since_prev\":1.5,\"km_from_home\":12.25,\"km_from_prev\":0.0,"
				+ "\"implied_speed_kmh\":0.0,\"hour_of_day\":23,\"is_night\":true,\"category\":\"shopping_net\","
				+ "\"is_new_device\":false,\"device_age_days\":10.0,\"customers_on_device\":2,"
				+ "\"failed_logins_1h\":2,\"password_changed_24h\":true,\"account_age_days\":100.0}");
	}

	@Test
	void definitionSerializesOnlyTheContractFields() {
		String json = jsonMapper.writeValueAsString(definition("tx_count_5m"));

		assertThat(json).isEqualTo("{\"name\":\"tx_count_5m\",\"type\":\"integer\","
				+ "\"description\":\"Customer's transactions in the last 5 minutes\"}");
		assertThat(jsonMapper.writeValueAsString(definition("category"))).contains("\"allowedValues\":[");
	}

	@Test
	void vectorRejectsAMissingOrExtraFeature() {
		Map<String, Object> missing = sampleValues();
		missing.remove("category");
		Map<String, Object> extra = sampleValues();
		extra.put("score", 0.5);

		assertThatThrownBy(() -> FeatureVector.of(missing)).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> FeatureVector.of(extra)).isInstanceOf(IllegalArgumentException.class);
	}

	private static FeatureDefinition definition(String name) {
		return FeatureCatalog.all().stream().filter(definition -> definition.name().equals(name)).findFirst()
			.orElseThrow();
	}

	private static Map<String, Object> sampleValues() {
		// Deliberately out of catalog order: the vector reorders it.
		Map<String, Object> values = new HashMap<>(Map.of("account_age_days", 100.0,
				"password_changed_24h", true, "failed_logins_1h", 2, "customers_on_device", 2, "device_age_days",
				10.0, "is_new_device", false, "category", "shopping_net", "is_night", true, "hour_of_day", 23));
		values.put("implied_speed_kmh", 0.0);
		values.put("km_from_prev", 0.0);
		values.put("km_from_home", 12.25);
		values.put("minutes_since_prev", 1.5);
		values.put("same_amount_counterparty_10m", 1);
		values.put("tx_count_1h", 4);
		values.put("tx_count_5m", 3);
		values.put("spend_24h", 200000.0);
		values.put("amount_vs_avg_30d", 0.625);
		values.put("amount", 50000.0);
		return values;
	}

}
