package com.monedasegura.decision.customer;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SessionEventRepository extends JpaRepository<SessionEvent, UUID> {

	// The device comes with the event: a replay compares its fingerprint outside any transaction.
	@EntityGraph(attributePaths = "device")
	Optional<SessionEvent> findByIdempotencyKey(String idempotencyKey);

	/** The customer's session events in {@code [from, to)}, newest first. */
	@Query("""
			SELECT e FROM SessionEvent e
			WHERE e.customer.id = :customerId AND e.occurredAt >= :from AND e.occurredAt < :to
			ORDER BY e.occurredAt DESC
			""")
	List<SessionEvent> findInWindow(UUID customerId, Instant from, Instant to);

}
