package com.monedasegura.decision.transaction;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TransactionRepository extends JpaRepository<Transaction, UUID> {

	Optional<Transaction> findByIdempotencyKey(String idempotencyKey);

	List<Transaction> findTop10ByCustomerIdAndOccurredAtBeforeOrderByOccurredAtDesc(UUID customerId, Instant before);

	boolean existsBySource(TransactionSource source);

}
