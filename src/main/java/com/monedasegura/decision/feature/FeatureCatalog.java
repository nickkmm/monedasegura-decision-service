package com.monedasegura.decision.feature;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The feature catalog v1 of monedasegura-infra/docs/features.md, in its exact order.
 */
public final class FeatureCatalog {

	public static final String AMOUNT = "amount";
	public static final String AMOUNT_VS_AVG_30D = "amount_vs_avg_30d";
	public static final String SPEND_24H = "spend_24h";
	public static final String TX_COUNT_5M = "tx_count_5m";
	public static final String TX_COUNT_1H = "tx_count_1h";
	public static final String SAME_AMOUNT_COUNTERPARTY_10M = "same_amount_counterparty_10m";
	public static final String MINUTES_SINCE_PREV = "minutes_since_prev";
	public static final String KM_FROM_HOME = "km_from_home";
	public static final String KM_FROM_PREV = "km_from_prev";
	public static final String IMPLIED_SPEED_KMH = "implied_speed_kmh";
	public static final String HOUR_OF_DAY = "hour_of_day";
	public static final String IS_NIGHT = "is_night";
	public static final String CATEGORY = "category";
	public static final String IS_NEW_DEVICE = "is_new_device";
	public static final String DEVICE_AGE_DAYS = "device_age_days";
	public static final String CUSTOMERS_ON_DEVICE = "customers_on_device";
	public static final String FAILED_LOGINS_1H = "failed_logins_1h";
	public static final String PASSWORD_CHANGED_24H = "password_changed_24h";
	public static final String ACCOUNT_AGE_DAYS = "account_age_days";
	public static final String SCORE = "score";

	public static final String UNKNOWN_CATEGORY = "unknown";

	private static final List<String> CATEGORIES = List.of("entertainment", "food_dining", "gas_transport",
			"grocery_net", "grocery_pos", "health_fitness", "home", "kids_pets", "misc_net", "misc_pos",
			"personal_care", "shopping_net", "shopping_pos", "travel", UNKNOWN_CATEGORY);

	private static final List<FeatureDefinition> VECTOR = List.of(
			feature(AMOUNT, FeatureType.NUMBER, null, "Transaction amount in COP"),
			feature(AMOUNT_VS_AVG_30D, FeatureType.NUMBER, 1.0,
					"amount / customer's average amount over the last 30 days"),
			feature(SPEND_24H, FeatureType.NUMBER, 0.0, "Sum of the customer's amounts in the last 24 h"),
			feature(TX_COUNT_5M, FeatureType.INTEGER, 0, "Customer's transactions in the last 5 minutes"),
			feature(TX_COUNT_1H, FeatureType.INTEGER, 0, "Customer's transactions in the last hour"),
			feature(SAME_AMOUNT_COUNTERPARTY_10M, FeatureType.INTEGER, 0,
					"Customer's transactions in the last 10 minutes with the same amount and the same counterparty"
							+ " as this one (BALANCE_QUERY and empty counterparties never match)"),
			feature(MINUTES_SINCE_PREV, FeatureType.NUMBER, 10080.0,
					"Minutes since the customer's previous transaction (default: one week)"),
			feature(KM_FROM_HOME, FeatureType.NUMBER, 0.0,
					"Distance from customer.home_latitude/longitude to the transaction"),
			feature(KM_FROM_PREV, FeatureType.NUMBER, 0.0, "Distance from the previous transaction's location"),
			feature(IMPLIED_SPEED_KMH, FeatureType.NUMBER, 0.0,
					"km_from_prev / (minutes_since_prev / 60), capped at 2000"),
			feature(HOUR_OF_DAY, FeatureType.INTEGER, null, "Local hour 0-23 of occurred_at"),
			feature(IS_NIGHT, FeatureType.BOOLEAN, null, "hour_of_day in 22-03"),
			new FeatureDefinition(CATEGORY, FeatureType.STRING, "Merchant category (transaction.category)",
					CATEGORIES, UNKNOWN_CATEGORY),
			feature(IS_NEW_DEVICE, FeatureType.BOOLEAN, true,
					"The device never appeared before in the customer's transactions or session events"),
			feature(DEVICE_AGE_DAYS, FeatureType.NUMBER, 0.0, "Days since device.first_seen_at"),
			feature(CUSTOMERS_ON_DEVICE, FeatureType.INTEGER, 1,
					"Distinct customers seen on this device in the last 30 days"),
			feature(FAILED_LOGINS_1H, FeatureType.INTEGER, 0,
					"Customer's LOGIN_FAILED session events in the last hour"),
			feature(PASSWORD_CHANGED_24H, FeatureType.BOOLEAN, false, "A PASSWORD_CHANGED event in the last 24 h"),
			feature(ACCOUNT_AGE_DAYS, FeatureType.NUMBER, null, "Days since customer.created_at"));

	private static final List<FeatureDefinition> ALL;

	private static final List<String> VECTOR_NAMES = VECTOR.stream().map(FeatureDefinition::name).toList();

	static {
		List<FeatureDefinition> all = new ArrayList<>(VECTOR);
		all.add(feature(SCORE, FeatureType.NUMBER, null, "Model output between 0 and 1; usable in rules only"));
		ALL = Collections.unmodifiableList(all);
	}

	private FeatureCatalog() {
	}

	/** The 19 features of the vector sent to the scoring-service, in catalog order. */
	public static List<FeatureDefinition> vector() {
		return VECTOR;
	}

	/** The vector features followed by the pseudo-feature {@code score}, as rules can use them. */
	public static List<FeatureDefinition> all() {
		return ALL;
	}

	public static List<String> vectorNames() {
		return VECTOR_NAMES;
	}

	private static FeatureDefinition feature(String name, FeatureType type, Object defaultValue,
			String description) {
		return new FeatureDefinition(name, type, description, null, defaultValue);
	}

}
