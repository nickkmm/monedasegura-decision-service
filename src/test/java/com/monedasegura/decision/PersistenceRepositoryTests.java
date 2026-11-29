package com.monedasegura.decision;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.monedasegura.decision.customer.Customer;
import com.monedasegura.decision.customer.CustomerRepository;
import com.monedasegura.decision.customer.Device;
import com.monedasegura.decision.customer.DeviceOs;
import com.monedasegura.decision.customer.DeviceRepository;
import com.monedasegura.decision.customer.SessionEvent;
import com.monedasegura.decision.customer.SessionEventRepository;
import com.monedasegura.decision.customer.SessionEventType;
import com.monedasegura.decision.decision.Decision;
import com.monedasegura.decision.decision.DecisionKind;
import com.monedasegura.decision.decision.DecisionRepository;
import com.monedasegura.decision.decision.Verdict;
import com.monedasegura.decision.transaction.Scenario;
import com.monedasegura.decision.transaction.Transaction;
import com.monedasegura.decision.transaction.TransactionRepository;
import com.monedasegura.decision.transaction.TransactionSource;
import com.monedasegura.decision.transaction.TransactionType;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class PersistenceRepositoryTests {

	private static final Instant OCCURRED_AT = Instant.parse("2026-11-28T15:30:00.123456Z");

	@Autowired
	private EntityManager entityManager;

	@Autowired
	private CustomerRepository customers;

	@Autowired
	private DeviceRepository devices;

	@Autowired
	private SessionEventRepository sessionEvents;

	@Autowired
	private TransactionRepository transactions;

	@Autowired
	private DecisionRepository decisions;

	@Test
	void savesAndReloadsATransactionWithItsDevice() {
		Device device = device();
		Transaction saved = transactions.save(transaction(customer(), device, "tx-roundtrip"));
		flushAndClear();

		Transaction reloaded = transactions.findByIdempotencyKey("tx-roundtrip").orElseThrow();

		assertThat(reloaded.getId()).isEqualTo(saved.getId());
		assertThat(reloaded.getDevice().getId()).isEqualTo(device.getId());
		assertThat(reloaded.getAmount()).isEqualByComparingTo(new BigDecimal("3500000.50"));
		assertThat(reloaded.getCurrency()).isEqualTo("COP");
		assertThat(reloaded.getType()).isEqualTo(TransactionType.TRANSFER);
		assertThat(reloaded.getSource()).isEqualTo(TransactionSource.SIMULATOR);
		assertThat(reloaded.getScenario()).isEqualTo(Scenario.ATO);
		assertThat(reloaded.getCategory()).isEqualTo("shopping_net");
		assertThat(reloaded.getOccurredAt()).isEqualTo(OCCURRED_AT);
	}

	@Test
	void savesAndReloadsADecisionWithItsFeatures() {
		Transaction transaction = transactions.save(transaction(customer(), device(), "tx-decision"));
		Decision decision = new Decision();
		decision.setTransaction(transaction);
		decision.setKind(DecisionKind.ORIGINAL);
		decision.setVerdict(Verdict.REVIEW);
		decision.setScore(new BigDecimal("0.7312"));
		decision.setFeaturesJson(Map.of("amount", 3500000.5, "is_new_device", true, "tx_count_1h", 2));
		decision.setLatencyMs(42);
		decision.setDecidedAt(OCCURRED_AT);
		UUID id = decisions.save(decision).getId();
		flushAndClear();

		Decision reloaded = decisions.findById(id).orElseThrow();

		assertThat(reloaded.getTransaction().getId()).isEqualTo(transaction.getId());
		assertThat(reloaded.getModelVersion()).isNull();
		assertThat(reloaded.getVerdict()).isEqualTo(Verdict.REVIEW);
		assertThat(reloaded.getScore()).isEqualByComparingTo(new BigDecimal("0.7312"));
		assertThat(reloaded.isDegraded()).isFalse();
		assertThat(reloaded.getFeaturesJson()).isNotEmpty()
			.containsEntry("is_new_device", true)
			.containsEntry("tx_count_1h", 2);
	}

	@Test
	void savesAndReloadsASessionEventWithItsIpAddress() {
		SessionEvent event = new SessionEvent();
		event.setCustomer(customer());
		event.setDevice(device());
		event.setEventType(SessionEventType.LOGIN_FAILED);
		event.setIpAddress("203.0.113.7");
		event.setIdempotencyKey("event-roundtrip");
		event.setOccurredAt(OCCURRED_AT);
		sessionEvents.save(event);
		flushAndClear();

		SessionEvent reloaded = sessionEvents.findByIdempotencyKey("event-roundtrip").orElseThrow();

		assertThat(reloaded.getIpAddress()).isEqualTo("203.0.113.7");
		assertThat(reloaded.getEventType()).isEqualTo(SessionEventType.LOGIN_FAILED);
		assertThat(reloaded.getOccurredAt()).isEqualTo(OCCURRED_AT);
	}

	@Test
	void rejectsADuplicateTransactionIdempotencyKey() {
		Customer customer = customer();
		Device device = device();
		transactions.saveAndFlush(transaction(customer, device, "tx-duplicate"));

		assertThatThrownBy(() -> transactions.saveAndFlush(transaction(customer, device, "tx-duplicate")))
			.isInstanceOf(DataIntegrityViolationException.class);
	}

	private Customer customer() {
		Customer customer = new Customer();
		customer.setFullName("Ana Gomez");
		customer.setDocumentNumber("1020304821");
		customer.setCountry("CO");
		customer.setHomeCity("Cali");
		customer.setHomeLatitude(3.4516);
		customer.setHomeLongitude(-76.5320);
		return customers.save(customer);
	}

	private Device device() {
		Device device = new Device();
		device.setFingerprint("fp-" + UUID.randomUUID());
		device.setOs(DeviceOs.ANDROID);
		device.setFirstSeenAt(OCCURRED_AT.truncatedTo(ChronoUnit.DAYS));
		return devices.save(device);
	}

	private static Transaction transaction(Customer customer, Device device, String idempotencyKey) {
		Transaction transaction = new Transaction();
		transaction.setCustomer(customer);
		transaction.setDevice(device);
		transaction.setType(TransactionType.TRANSFER);
		transaction.setCategory("shopping_net");
		transaction.setAmount(new BigDecimal("3500000.50"));
		transaction.setCurrency("COP");
		transaction.setLatitude(4.7110);
		transaction.setLongitude(-74.0721);
		transaction.setCounterparty("ACC-998877");
		transaction.setSource(TransactionSource.SIMULATOR);
		transaction.setScenario(Scenario.ATO);
		transaction.setIdempotencyKey(idempotencyKey);
		transaction.setOccurredAt(OCCURRED_AT);
		return transaction;
	}

	private void flushAndClear() {
		entityManager.flush();
		entityManager.clear();
	}

}
