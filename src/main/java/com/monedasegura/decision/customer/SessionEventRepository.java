package com.monedasegura.decision.customer;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SessionEventRepository extends JpaRepository<SessionEvent, UUID> {

	Optional<SessionEvent> findByIdempotencyKey(String idempotencyKey);

}
