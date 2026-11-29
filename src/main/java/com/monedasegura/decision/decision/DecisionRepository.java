package com.monedasegura.decision.decision;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DecisionRepository extends JpaRepository<Decision, UUID> {

	Optional<Decision> findFirstByTransactionIdAndKind(UUID transactionId, DecisionKind kind);

	List<Decision> findByTransactionIdOrderByDecidedAtAsc(UUID transactionId);

}
