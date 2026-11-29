package com.monedasegura.decision.feature;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import com.monedasegura.decision.TestcontainersConfiguration;
import com.monedasegura.decision.customer.Customer;
import com.monedasegura.decision.customer.CustomerRepository;
import com.monedasegura.decision.customer.Device;
import com.monedasegura.decision.customer.DeviceOs;
import com.monedasegura.decision.customer.DeviceRepository;
import com.monedasegura.decision.customer.SessionEvent;
import com.monedasegura.decision.customer.SessionEventRepository;
import com.monedasegura.decision.customer.SessionEventType;
import com.monedasegura.decision.transaction.Transaction;
import com.monedasegura.decision.transaction.TransactionRepository;
import com.monedasegura.decision.transaction.TransactionSource;
import com.monedasegura.decision.transaction.TransactionType;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class FeatureServiceTests {

	// 10:30 in America/Bogota
	private static final Instant AT = Instant.parse("2026-11-28T15:30:00Z");

	private static final double BOGOTA_LAT = 4.7110;
	private static final double BOGOTA_LON = -74.0721;
	private static final double MEDELLIN_LAT = 6.2442;
	private static final double MEDELLIN_LON = -75.5812;
	private static final double CALI_LAT = 3.4516;
	private static final double CALI_LON = -76.5320;

	@Autowired
	private FeatureService features;

	@Autowired
	private EntityManager entityManager;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private CustomerRepository customers;

	@Autowired
	private DeviceRepository devices;

	@Autowired
	private SessionEventRepository sessionEvents;

	@Autowired
	private TransactionRepository transactions;

	@Test
	void computesEveryFeatureFromAScriptedHistory() {
		Customer customer = customer(AT.minus(Duration.ofDays(100)));
		Device device = device(AT.minus(Duration.ofDays(10)));
		transaction(customer, device, TransactionType.DEBIT, "20000.00", "other", AT.minus(minutes(1)));
		transaction(customer, device, TransactionType.TRANSFER, "10000.00", null, AT.minus(minutes(2)));
		transaction(customer, device, TransactionType.DEBIT, "50000.00", " Shop ", AT.minus(minutes(4)));
		transaction(customer, device, TransactionType.BALANCE_QUERY, "7777.00", null, AT.minus(minutes(30)));
		transaction(customer, device, TransactionType.DEBIT, "120000.00", "shop", AT.minus(Duration.ofHours(3)));
		transaction(customer, device, TransactionType.CREDIT, "200000.00", "employer", AT.minus(Duration.ofDays(10)));
		transaction(customer, device, TransactionType.DEBIT, "999999.00", "old", AT.minus(Duration.ofDays(40)));
		sessionEvent(customer, device, SessionEventType.LOGIN_FAILED, AT.minus(minutes(10)));
		sessionEvent(customer, device, SessionEventType.LOGIN_FAILED, AT.minus(minutes(50)));
		sessionEvent(customer, device, SessionEventType.LOGIN_FAILED, AT.minus(Duration.ofHours(2)));
		sessionEvent(customer, device, SessionEventType.PASSWORD_CHANGED, AT.minus(Duration.ofHours(23)));
		sessionEvent(customer(AT.minus(Duration.ofDays(50))), device, SessionEventType.LOGIN_OK,
				AT.minus(Duration.ofDays(5)));
		sessionEvent(customer(AT.minus(Duration.ofDays(50))), device, SessionEventType.LOGIN_OK,
				AT.minus(Duration.ofDays(31)));
		flush();

		FeatureVector vector = features.compute(input(customer.getId(), device.getId(), "shopping_net", "50000.00",
				"shop", AT, null));

		assertThat(vector.asMap().keySet()).containsExactlyElementsOf(FeatureCatalog.vectorNames());
		assertThat(vector.get("amount")).isEqualTo(50000.0);
		// Average of the five non-BALANCE_QUERY amounts in 30 days: 400000 / 5
		assertThat(vector.get("amount_vs_avg_30d")).isEqualTo(50000.0 / 80000.0);
		assertThat(vector.get("spend_24h")).isEqualTo(200000.0);
		assertThat(vector.get("tx_count_5m")).isEqualTo(3);
		assertThat(vector.get("tx_count_1h")).isEqualTo(4);
		assertThat(vector.get("same_amount_counterparty_10m")).isEqualTo(1);
		assertThat(vector.get("minutes_since_prev")).isEqualTo(1.0);
		assertThat(vector.get("km_from_home"))
			.isEqualTo(Haversine.km(CALI_LAT, CALI_LON, BOGOTA_LAT, BOGOTA_LON));
		assertThat((Double) vector.get("km_from_home")).isCloseTo(300.0, within(15.0));
		assertThat(vector.get("km_from_prev")).isEqualTo(0.0);
		assertThat(vector.get("implied_speed_kmh")).isEqualTo(0.0);
		assertThat(vector.get("hour_of_day")).isEqualTo(10);
		assertThat(vector.get("is_night")).isEqualTo(false);
		assertThat(vector.get("category")).isEqualTo("shopping_net");
		assertThat(vector.get("is_new_device")).isEqualTo(false);
		assertThat(vector.get("device_age_days")).isEqualTo(10.0);
		assertThat(vector.get("customers_on_device")).isEqualTo(2);
		assertThat(vector.get("failed_logins_1h")).isEqualTo(2);
		assertThat(vector.get("password_changed_24h")).isEqualTo(true);
		assertThat(vector.get("account_age_days")).isEqualTo(100.0);
	}

	@Test
	void balanceQueryRaisesTheHourlyCountButNotTheAverage() {
		Customer customer = customer(AT.minus(Duration.ofDays(100)));
		Device device = device(AT.minus(Duration.ofDays(10)));
		transaction(customer, device, TransactionType.DEBIT, "40000.00", "shop", AT.minus(Duration.ofHours(2)));
		flush();
		FeatureInput input = input(customer.getId(), device.getId(), "home", "10000.00", "shop", AT, null);
		FeatureVector before = features.compute(input);

		transaction(customer, device, TransactionType.BALANCE_QUERY, "90000.00", null, AT.minus(minutes(20)));
		flush();
		FeatureVector after = features.compute(input);

		assertThat(after.get("tx_count_1h")).isEqualTo((Integer) before.get("tx_count_1h") + 1);
		assertThat(after.get("amount_vs_avg_30d")).isEqualTo(before.get("amount_vs_avg_30d")).isEqualTo(0.25);
		assertThat(after.get("spend_24h")).isEqualTo(40000.0);
	}

	@Test
	void aCustomerWithNoHistoryGetsTheDefaults() {
		Customer customer = customer(AT);
		Device device = device(AT);
		flush();

		FeatureVector vector = features.compute(input(customer.getId(), device.getId(), null, "25000.00", "shop",
				AT, null));

		assertThat(vector.get("minutes_since_prev")).isEqualTo(10080.0);
		assertThat(vector.get("km_from_prev")).isEqualTo(0.0);
		assertThat(vector.get("implied_speed_kmh")).isEqualTo(0.0);
		assertThat(vector.get("amount_vs_avg_30d")).isEqualTo(1.0);
		assertThat(vector.get("spend_24h")).isEqualTo(0.0);
		assertThat(vector.get("tx_count_5m")).isEqualTo(0);
		assertThat(vector.get("tx_count_1h")).isEqualTo(0);
		assertThat(vector.get("same_amount_counterparty_10m")).isEqualTo(0);
		assertThat(vector.get("failed_logins_1h")).isEqualTo(0);
		assertThat(vector.get("password_changed_24h")).isEqualTo(false);
		assertThat(vector.get("is_new_device")).isEqualTo(true);
		assertThat(vector.get("customers_on_device")).isEqualTo(1);
		assertThat(vector.get("account_age_days")).isEqualTo(0.0);
		assertThat(vector.get("device_age_days")).isEqualTo(0.0);
		assertThat(vector.get("category")).isEqualTo("unknown");
		assertThat(vector.get("amount")).isEqualTo(25000.0);
	}

	@Test
	void aMissingDeviceGetsTheDeviceDefaults() {
		Customer customer = customer(AT.minus(Duration.ofDays(3)));
		flush();

		FeatureVector withoutDevice = features.compute(input(customer.getId(), null, " ", "25000.00", null, AT,
				null));
		FeatureVector unknownDevice = features.compute(input(customer.getId(), UUID.randomUUID(), "home",
				"25000.00", null, AT, null));

		for (FeatureVector vector : new FeatureVector[] { withoutDevice, unknownDevice }) {
			assertThat(vector.get("is_new_device")).isEqualTo(true);
			assertThat(vector.get("device_age_days")).isEqualTo(0.0);
			assertThat(vector.get("customers_on_device")).isEqualTo(1);
			assertThat(vector.get("account_age_days")).isEqualTo(3.0);
		}
		assertThat(withoutDevice.get("category")).isEqualTo("unknown");
	}

	@Test
	void anUnknownCustomerThrows() {
		assertThatThrownBy(() -> features.compute(input(UUID.randomUUID(), null, "home", "1000.00", null, AT, null)))
			.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void travelFromBogotaToMedellinInHalfAnHourIsImpossible() {
		Customer customer = customer(AT.minus(Duration.ofDays(100)));
		Device device = device(AT.minus(Duration.ofDays(10)));
		Transaction previous = transaction(customer, device, TransactionType.DEBIT, "10000.00", "shop",
				AT.minus(minutes(30)));
		previous.setLatitude(BOGOTA_LAT);
		previous.setLongitude(BOGOTA_LON);
		flush();

		FeatureInput input = new FeatureInput(customer.getId(), device.getId(), TransactionType.DEBIT, "travel",
				new BigDecimal("10000.00"), MEDELLIN_LAT, MEDELLIN_LON, "airline", AT, null);
		FeatureVector vector = features.compute(input);

		assertThat(vector.get("minutes_since_prev")).isEqualTo(30.0);
		assertThat((Double) vector.get("km_from_prev")).isCloseTo(240.0, within(5.0));
		assertThat((Double) vector.get("implied_speed_kmh")).isCloseTo(480.0, within(10.0));
	}

	@Test
	void hourOfDayAndIsNightUseColombiaTime() {
		Customer customer = customer(AT.minus(Duration.ofDays(100)));
		flush();

		assertHour(customer, "2026-11-28T04:30:00Z", 23, true);
		assertHour(customer, "2026-11-28T08:59:00Z", 3, true);
		assertHour(customer, "2026-11-28T09:00:00Z", 4, false);
		assertHour(customer, "2026-11-29T02:59:00Z", 21, false);
	}

	@Test
	void anExcludedTransactionNeverCounts() {
		Customer customer = customer(AT.minus(Duration.ofDays(100)));
		Device home = device(AT.minus(Duration.ofDays(60)));
		Device fresh = device(AT.minus(Duration.ofDays(1)));
		transaction(customer, home, TransactionType.DEBIT, "30000.00", "shop", AT.minus(Duration.ofHours(5)));
		flush();
		FeatureInput withoutRow = input(customer.getId(), fresh.getId(), "home", "30000.00", "shop", AT, null);
		FeatureVector baseline = features.compute(withoutRow);

		Transaction excluded = transaction(customer, fresh, TransactionType.DEBIT, "30000.00", "Shop",
				AT.minus(minutes(2)));
		flush();
		FeatureVector counted = features.compute(withoutRow);
		FeatureVector skipped = features.compute(input(customer.getId(), fresh.getId(), "home", "30000.00", "shop",
				AT, excluded.getId()));

		assertThat(counted).isNotEqualTo(baseline);
		assertThat(counted.get("tx_count_5m")).isEqualTo(1);
		assertThat(counted.get("same_amount_counterparty_10m")).isEqualTo(1);
		assertThat(counted.get("is_new_device")).isEqualTo(false);
		assertThat(skipped).isEqualTo(baseline);
	}

	@Test
	void anExcludedTransactionOfAnotherCustomerDoesNotCountOnTheDevice() {
		Customer customer = customer(AT.minus(Duration.ofDays(100)));
		Device device = device(AT.minus(Duration.ofDays(60)));
		sessionEvent(customer, device, SessionEventType.LOGIN_OK, AT.minus(Duration.ofDays(2)));
		flush();
		FeatureInput withoutRow = input(customer.getId(), device.getId(), "home", "30000.00", "shop", AT, null);
		FeatureVector baseline = features.compute(withoutRow);

		Transaction excluded = transaction(customer(AT.minus(Duration.ofDays(9))), device, TransactionType.DEBIT,
				"30000.00", "shop", AT.minus(Duration.ofDays(1)));
		flush();
		FeatureVector counted = features.compute(withoutRow);
		FeatureVector skipped = features.compute(input(customer.getId(), device.getId(), "home", "30000.00", "shop",
				AT, excluded.getId()));

		assertThat(counted.get("customers_on_device")).isEqualTo(2);
		assertThat(skipped).isEqualTo(baseline);
		assertThat(skipped.get("customers_on_device")).isEqualTo(1);
	}

	@Test
	void rowsAtOrAfterTheTransactionNeverCount() {
		Customer customer = customer(AT.minus(Duration.ofDays(100)));
		Device device = device(AT.minus(Duration.ofDays(10)));
		flush();
		FeatureInput input = input(customer.getId(), device.getId(), "home", "30000.00", "shop", AT, null);
		FeatureVector baseline = features.compute(input);

		Customer other = customer(AT.minus(Duration.ofDays(100)));
		for (Instant at : new Instant[] { AT, AT.plus(minutes(1)) }) {
			transaction(customer, device, TransactionType.DEBIT, "30000.00", "shop", at);
			transaction(customer, device, TransactionType.BALANCE_QUERY, "0.00", null, at);
			transaction(other, device, TransactionType.DEBIT, "30000.00", "shop", at);
			sessionEvent(customer, device, SessionEventType.LOGIN_FAILED, at);
			sessionEvent(customer, device, SessionEventType.PASSWORD_CHANGED, at);
			sessionEvent(other, device, SessionEventType.LOGIN_OK, at);
		}
		flush();

		assertThat(features.compute(input)).isEqualTo(baseline);
		assertThat(baseline.get("is_new_device")).isEqualTo(true);
		assertThat(baseline.get("customers_on_device")).isEqualTo(1);
		assertThat(baseline.get("minutes_since_prev")).isEqualTo(10080.0);
	}

	private void assertHour(Customer customer, String occurredAt, int hour, boolean night) {
		FeatureVector vector = features.compute(input(customer.getId(), null, "home", "1000.00", null,
				Instant.parse(occurredAt), null));
		assertThat(vector.get("hour_of_day")).isEqualTo(hour);
		assertThat(vector.get("is_night")).isEqualTo(night);
	}

	private static FeatureInput input(UUID customerId, UUID deviceId, String category, String amount,
			String counterparty, Instant occurredAt, UUID excludeTransactionId) {
		return new FeatureInput(customerId, deviceId, TransactionType.DEBIT, category, new BigDecimal(amount),
				BOGOTA_LAT, BOGOTA_LON, counterparty, occurredAt, excludeTransactionId);
	}

	private Customer customer(Instant createdAt) {
		Customer customer = new Customer();
		customer.setFullName("Ana Gomez");
		customer.setDocumentNumber("1020304821");
		customer.setCountry("CO");
		customer.setHomeCity("Cali");
		customer.setHomeLatitude(CALI_LAT);
		customer.setHomeLongitude(CALI_LON);
		customers.saveAndFlush(customer);
		// created_at is set by Hibernate on insert; move it to the scripted time.
		jdbc.sql("UPDATE customer SET created_at = :createdAt WHERE id = :id")
			.param("createdAt", createdAt.atOffset(ZoneOffset.UTC))
			.param("id", customer.getId())
			.update();
		return customer;
	}

	private Device device(Instant firstSeenAt) {
		Device device = new Device();
		device.setFingerprint("fp-" + UUID.randomUUID());
		device.setOs(DeviceOs.ANDROID);
		device.setFirstSeenAt(firstSeenAt);
		return devices.save(device);
	}

	private Transaction transaction(Customer customer, Device device, TransactionType type, String amount,
			String counterparty, Instant occurredAt) {
		Transaction transaction = new Transaction();
		transaction.setCustomer(customer);
		transaction.setDevice(device);
		transaction.setType(type);
		transaction.setCategory("shopping_net");
		transaction.setAmount(new BigDecimal(amount));
		transaction.setCurrency("COP");
		transaction.setLatitude(BOGOTA_LAT);
		transaction.setLongitude(BOGOTA_LON);
		transaction.setCounterparty(counterparty);
		transaction.setSource(TransactionSource.SIMULATOR);
		transaction.setIdempotencyKey("tx-" + UUID.randomUUID());
		transaction.setOccurredAt(occurredAt);
		return transactions.save(transaction);
	}

	private void sessionEvent(Customer customer, Device device, SessionEventType type, Instant occurredAt) {
		SessionEvent event = new SessionEvent();
		event.setCustomer(customer);
		event.setDevice(device);
		event.setEventType(type);
		event.setIdempotencyKey("event-" + UUID.randomUUID());
		event.setOccurredAt(occurredAt);
		sessionEvents.save(event);
	}

	private void flush() {
		entityManager.flush();
	}

	private static Duration minutes(long minutes) {
		return Duration.ofMinutes(minutes);
	}

}
