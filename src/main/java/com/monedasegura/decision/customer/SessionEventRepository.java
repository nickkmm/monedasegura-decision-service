package com.monedasegura.decision.customer;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SessionEventRepository extends JpaRepository<SessionEvent, UUID> {

	// The device comes with the event: a replay compares its fingerprint outside any transaction.
	@EntityGraph(attributePaths = "device")
	Optional<SessionEvent> findByIdempotencyKey(String idempotencyKey);

}
