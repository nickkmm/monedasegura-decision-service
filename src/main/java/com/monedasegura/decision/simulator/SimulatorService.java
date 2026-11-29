package com.monedasegura.decision.simulator;

import com.monedasegura.decision.customer.Customer;
import com.monedasegura.decision.customer.CustomerMasker;
import com.monedasegura.decision.customer.CustomerRepository;
import com.monedasegura.decision.customer.SessionEventInput;
import com.monedasegura.decision.customer.SessionEventResponse;
import com.monedasegura.decision.customer.SessionEventService;
import com.monedasegura.decision.customer.SessionEventType;
import com.monedasegura.decision.decision.DecisionPipeline;
import com.monedasegura.decision.decision.TransactionCommand;
import com.monedasegura.decision.transaction.TransactionResult;
import com.monedasegura.decision.transaction.TransactionSource;
import com.monedasegura.decision.transaction.TransactionType;
import com.monedasegura.decision.web.FieldValidationException;
import com.monedasegura.decision.web.NotFoundException;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.random.RandomGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/**
 * Generates a scenario from a customer's habits ({@code docs/data.md} §3) and submits every event, in time order and
 * one at a time, through {@link SessionEventService} and {@link DecisionPipeline}, as separate API calls would. The
 * run is not one database transaction: each event commits before the next one is computed.
 */
@Service
public class SimulatorService {

	private static final Logger log = LoggerFactory.getLogger(SimulatorService.class);

	private static final ZoneId BOGOTA = ZoneId.of("America/Bogota");

	private static final String CURRENCY = "COP";

	private static final double EARTH_RADIUS_KM = 6371.0;

	private static final double NEAR_HOME_KM = 5.0;

	private static final double FAR_FROM_HOME_KM = 300.0;

	private static final Duration NORMAL_SPACING = Duration.ofMinutes(15);

	private static final int CARD_FRAUD_MIN_COUNT = 3;

	private static final double ATO_MIN_AMOUNT = 2_000_000;

	private static final double ORIGINATION_MIN_AMOUNT = 3_000_000;

	private static final double ORIGINATION_MAX_AMOUNT = 9_000_000;

	private static final List<SessionEventType> ATO_SESSION = List.of(SessionEventType.LOGIN_FAILED,
			SessionEventType.LOGIN_FAILED, SessionEventType.LOGIN_FAILED, SessionEventType.LOGIN_OK,
			SessionEventType.PASSWORD_CHANGED, SessionEventType.DEVICE_REGISTERED);

	private static final List<String> ONLINE_CATEGORIES = List.of("shopping_net", "misc_net");

	private static final List<String> ONLINE_MERCHANTS = List.of("TiendaVirtual Express", "MegaCompras Online",
			"ElectroWeb Store", "ModaClick Digital", "GamerZone Online");

	private static final List<String> RECIPIENTS = List.of("Inversiones El Dorado SAS", "Julián Andrés Quintero",
			"Comercializadora Andina Ltda", "Sandra Milena Cárdenas", "Distribuciones Caribe SAS");

	private static final List<String> FIRST_NAMES = List.of("Andrés", "Camila", "Santiago", "Laura", "Mateo",
			"Daniela", "Sebastián", "Juliana", "Felipe", "Paola");

	private static final List<String> SURNAMES = List.of("Rodríguez", "Martínez", "García", "López", "Hernández",
			"Ramírez", "Torres", "Moreno", "Vargas", "Rojas");

	private static final List<String> DOCUMENTS = List.of("1020304050", "1098765432", "1143856271", "1032459876",
			"1017283946", "1061748392", "1128394756", "1090472638");

	private final CustomerRepository customers;

	private final CustomerHabitsReader habitsReader;

	private final DecisionPipeline pipeline;

	private final SessionEventService sessionEvents;

	private final JdbcClient jdbc;

	private final RandomGenerator random;

	public SimulatorService(CustomerRepository customers, CustomerHabitsReader habitsReader,
			DecisionPipeline pipeline, SessionEventService sessionEvents, JdbcClient jdbc, RandomGenerator random) {
		this.customers = customers;
		this.habitsReader = habitsReader;
		this.pipeline = pipeline;
		this.sessionEvents = sessionEvents;
		this.jdbc = jdbc;
		this.random = random;
	}

	/**
	 * Generates and submits one run.
	 * @throws FieldValidationException if {@code customerId} is missing and the scenario needs it
	 * @throws NotFoundException if the customer does not exist
	 */
	public SimulationResult run(SimulationRequest request) {
		Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
		Customer customer = (request.scenario() == SimulationScenario.ORIGINATION) ? newCustomer(now)
				: existingCustomer(request.customerId());
		Run run = new Run(customer.getId(), request.scenario(), habitsReader.read(customer, now));
		switch (request.scenario()) {
			case NORMAL -> normal(run, request.count(), now);
			case CARD_FRAUD -> cardFraud(run, Math.max(request.count(), CARD_FRAUD_MIN_COUNT), now);
			case ATO -> ato(run, now);
			case ORIGINATION -> origination(run, now);
		}

		List<SessionEventResponse> submittedEvents = new ArrayList<>();
		List<TransactionResult> results = new ArrayList<>();
		run.events.sort(Comparator.comparing(Event::occurredAt));
		for (Event event : run.events) {
			switch (event) {
				case SessionStep step ->
					submittedEvents.add(sessionEvents.submit(step.input(), UUID.randomUUID().toString()).event());
				case TransactionStep step ->
					results.add(pipeline.submit(step.command(), UUID.randomUUID().toString()).result());
			}
		}
		log.info("Simulated {} for customer {}: {} session events, {} transactions", request.scenario(),
				customer.getId(), submittedEvents.size(), results.size());
		return new SimulationResult(request.scenario(), CustomerMasker.mask(customer), submittedEvents, results);
	}

	private Customer existingCustomer(UUID customerId) {
		if (customerId == null) {
			throw new FieldValidationException(List.of(new FieldValidationException.Item("customerId",
					"must not be null unless the scenario is ORIGINATION")));
		}
		return customers.findById(customerId)
			.orElseThrow(() -> new NotFoundException("Customer " + customerId + " not found"));
	}

	// Inserted with SQL so created_at keeps its value: the entity always stamps the current time.
	private Customer newCustomer(Instant now) {
		City home = pick(City.ALL);
		String fullName = pick(FIRST_NAMES) + " " + pick(SURNAMES) + " " + pick(SURNAMES);
		UUID id = jdbc.sql("""
				INSERT INTO customer (full_name, document_number, country, home_city, home_latitude, home_longitude,
				    created_at)
				VALUES (:fullName, :document, 'CO', :city, :latitude, :longitude, :createdAt)
				RETURNING id
				""")
			.param("fullName", fullName)
			.param("document", pick(DOCUMENTS))
			.param("city", home.name())
			.param("latitude", home.latitude())
			.param("longitude", home.longitude())
			.param("createdAt", now.minus(Duration.ofMinutes(15)).atOffset(ZoneOffset.UTC))
			.query(UUID.class)
			.single();
		return customers.findById(id).orElseThrow();
	}

	private void normal(Run run, int count, Instant now) {
		String device = usualDevice(run.habits);
		double average = run.habits.averageAmount().doubleValue();
		for (int i = 0; i < count; i++) {
			run.transaction(device, TransactionType.DEBIT, pick(run.habits.categories()),
					amount(average * random.nextDouble(0.5, 1.5)), nearHome(run.habits),
					pick(run.habits.counterparties()), now.minus(NORMAL_SPACING.multipliedBy(count - 1 - i)));
		}
	}

	private void cardFraud(Run run, int count, Instant now) {
		List<Duration> offsets = new ArrayList<>();
		offsets.add(Duration.ZERO);
		for (int i = 1; i < count; i++) {
			offsets.add(offsets.get(i - 1).plusSeconds(random.nextLong(60, 181)));
		}
		// The most recent 01:00 in Bogotá whose whole burst is not in the future.
		ZonedDateTime start = now.atZone(BOGOTA).toLocalDate().atTime(1, 0).atZone(BOGOTA);
		if (start.toInstant().plus(offsets.getLast()).isAfter(now)) {
			start = start.minusDays(1);
		}
		String device = usualDevice(run.habits);
		double average = run.habits.averageAmount().doubleValue();
		BigDecimal firstAmount = null;
		String firstCounterparty = null;
		for (int i = 0; i < count; i++) {
			BigDecimal amount = amount(average * random.nextDouble(5, 10));
			String counterparty = pick(ONLINE_MERCHANTS);
			if (i == 0) {
				firstAmount = amount;
				firstCounterparty = counterparty;
			}
			else if (i == 1) {
				// A card test: the second charge repeats the first one.
				amount = firstAmount;
				counterparty = firstCounterparty;
			}
			run.transaction(device, TransactionType.DEBIT, pick(ONLINE_CATEGORIES), amount, nearHome(run.habits),
					counterparty, start.toInstant().plus(offsets.get(i)));
		}
	}

	private void ato(Run run, Instant now) {
		String attackerDevice = newFingerprint();
		for (int i = 0; i < ATO_SESSION.size(); i++) {
			run.session(attackerDevice, ATO_SESSION.get(i), now.minus(Duration.ofMinutes(10 - i)));
		}
		City far = farCity(run.habits);
		double[] location = { far.latitude(), far.longitude() };
		BigDecimal amount = amount(Math.max(ATO_MIN_AMOUNT, run.habits.averageAmount().doubleValue() * 8));
		// Each transfer on its own unseen device, so both are on a new device (is_new_device).
		run.transaction(newFingerprint(), TransactionType.TRANSFER, null, amount, location, pick(RECIPIENTS),
				now.minus(Duration.ofMinutes(1)));
		run.transaction(newFingerprint(), TransactionType.TRANSFER, null, amount, location, pick(RECIPIENTS), now);
	}

	private void origination(Run run, Instant now) {
		String device = newFingerprint();
		run.session(device, SessionEventType.DEVICE_REGISTERED, now.minus(Duration.ofMinutes(14)));
		run.session(device, SessionEventType.LOGIN_OK, now.minus(Duration.ofMinutes(13)));
		for (Duration before : List.of(Duration.ofMinutes(4), Duration.ofMinutes(2), Duration.ZERO)) {
			run.transaction(device, TransactionType.TRANSFER, null,
					amount(random.nextDouble(ORIGINATION_MIN_AMOUNT, ORIGINATION_MAX_AMOUNT)), nearHome(run.habits),
					pick(RECIPIENTS), now.minus(before));
		}
	}

	private static String usualDevice(CustomerHabits habits) {
		return (habits.deviceFingerprint() != null) ? habits.deviceFingerprint() : newFingerprint();
	}

	/** A random city at least 300 km from home, or the farthest one if none is. */
	private City farCity(CustomerHabits habits) {
		List<City> far = City.ALL.stream()
			.filter(city -> city.km(habits.homeLatitude(), habits.homeLongitude()) >= FAR_FROM_HOME_KM)
			.toList();
		if (far.isEmpty()) {
			return City.ALL.stream()
				.max(Comparator.comparingDouble(city -> city.km(habits.homeLatitude(), habits.homeLongitude())))
				.orElseThrow();
		}
		return pick(far);
	}

	/** A random point within 5 km of home, as {latitude, longitude}. */
	private double[] nearHome(CustomerHabits habits) {
		double distance = NEAR_HOME_KM * Math.sqrt(random.nextDouble());
		double bearing = random.nextDouble(0, 2 * Math.PI);
		double latitude = habits.homeLatitude() + Math.toDegrees(distance / EARTH_RADIUS_KM * Math.cos(bearing));
		double longitude = habits.homeLongitude() + Math.toDegrees(distance / EARTH_RADIUS_KM * Math.sin(bearing))
				/ Math.cos(Math.toRadians(habits.homeLatitude()));
		return new double[] { latitude, longitude };
	}

	/** Whole COP, rounded to the nearest 100. */
	private static BigDecimal amount(double value) {
		return BigDecimal.valueOf(Math.round(value / 100) * 100);
	}

	private <T> T pick(List<T> values) {
		return values.get(random.nextInt(values.size()));
	}

	private static String newFingerprint() {
		return "sim-" + UUID.randomUUID();
	}

	/** The events of one run, before they are put in time order. */
	private static final class Run {

		private final UUID customerId;

		private final SimulationScenario scenario;

		private final CustomerHabits habits;

		private final List<Event> events = new ArrayList<>();

		private Run(UUID customerId, SimulationScenario scenario, CustomerHabits habits) {
			this.customerId = customerId;
			this.scenario = scenario;
			this.habits = habits;
		}

		private void session(String fingerprint, SessionEventType type, Instant occurredAt) {
			events.add(new SessionStep(new SessionEventInput(customerId, fingerprint, type, null, occurredAt)));
		}

		private void transaction(String fingerprint, TransactionType type, String category, BigDecimal amount,
				double[] location, String counterparty, Instant occurredAt) {
			events.add(new TransactionStep(new TransactionCommand(customerId, fingerprint, null, type, category,
					amount, CURRENCY, location[0], location[1], counterparty, occurredAt, TransactionSource.SIMULATOR,
					scenario.scenario())));
		}

	}

	private sealed interface Event permits SessionStep, TransactionStep {

		Instant occurredAt();

	}

	private record SessionStep(SessionEventInput input) implements Event {

		@Override
		public Instant occurredAt() {
			return input.occurredAt();
		}

	}

	private record TransactionStep(TransactionCommand command) implements Event {

		@Override
		public Instant occurredAt() {
			return command.occurredAt();
		}

	}

}
