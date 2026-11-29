package com.monedasegura.decision.simulator;

import com.monedasegura.decision.customer.Customer;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Reads {@link CustomerHabits} over the window {@code [now - 90 d, now)}. */
@Component
class CustomerHabitsReader {

	static final BigDecimal DEFAULT_AVERAGE = BigDecimal.valueOf(150_000);

	static final List<String> DEFAULT_CATEGORIES = List.of("grocery_pos");

	static final List<String> DEFAULT_COUNTERPARTIES = List.of("Supermercado La Canasta", "Droguería San Rafael",
			"Panadería El Trigal");

	private static final Duration WINDOW = Duration.ofDays(90);

	private static final int TOP = 3;

	private final JdbcClient jdbc;

	CustomerHabitsReader(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/** The habits of {@code customer}, with the defaults for what it has never done. */
	CustomerHabits read(Customer customer, Instant now) {
		OffsetDateTime from = now.minus(WINDOW).atOffset(ZoneOffset.UTC);
		OffsetDateTime at = now.atOffset(ZoneOffset.UTC);
		BigDecimal average = jdbc.sql("""
				SELECT COALESCE(AVG(amount), :fallback) FROM transaction
				WHERE customer_id = :customerId AND occurred_at >= :from AND occurred_at < :at
				  AND type <> 'BALANCE_QUERY'
				""")
			.param("customerId", customer.getId())
			.param("from", from)
			.param("at", at)
			.param("fallback", DEFAULT_AVERAGE)
			.query(BigDecimal.class)
			.single();
		List<String> categories = jdbc.sql("""
				SELECT category FROM transaction
				WHERE customer_id = :customerId AND occurred_at >= :from AND occurred_at < :at
				  AND category IS NOT NULL
				GROUP BY category
				ORDER BY count(*) DESC, category
				LIMIT :top
				""")
			.param("customerId", customer.getId())
			.param("from", from)
			.param("at", at)
			.param("top", TOP)
			.query(String.class)
			.list();
		List<String> counterparties = jdbc.sql("""
				SELECT counterparty FROM transaction
				WHERE customer_id = :customerId AND occurred_at >= :from AND occurred_at < :at
				  AND counterparty IS NOT NULL AND trim(counterparty) <> ''
				GROUP BY counterparty
				ORDER BY count(*) DESC, counterparty
				LIMIT :top
				""")
			.param("customerId", customer.getId())
			.param("from", from)
			.param("at", at)
			.param("top", TOP)
			.query(String.class)
			.list();
		String fingerprint = jdbc.sql("""
				SELECT d.fingerprint
				FROM (SELECT device_id FROM transaction WHERE customer_id = :customerId AND device_id IS NOT NULL
				      UNION ALL
				      SELECT device_id FROM session_event WHERE customer_id = :customerId) used
				JOIN device d ON d.id = used.device_id
				GROUP BY d.fingerprint
				ORDER BY count(*) DESC, d.fingerprint
				LIMIT 1
				""")
			.param("customerId", customer.getId())
			.query(String.class)
			.optional()
			.orElse(null);
		return new CustomerHabits(average, categories.isEmpty() ? DEFAULT_CATEGORIES : categories,
				counterparties.isEmpty() ? DEFAULT_COUNTERPARTIES : counterparties, customer.getHomeLatitude(),
				customer.getHomeLongitude(), fingerprint);
	}

}
