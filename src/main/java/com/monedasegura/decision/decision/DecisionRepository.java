package com.monedasegura.decision.decision;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface DecisionRepository extends JpaRepository<Decision, UUID> {

	Optional<Decision> findFirstByTransactionIdAndKind(UUID transactionId, DecisionKind kind);

	List<Decision> findByTransactionIdOrderByDecidedAtAsc(UUID transactionId);

	boolean existsByTransactionIdAndKind(UUID transactionId, DecisionKind kind);

	/** The decision with its transaction and model loaded, for use outside a database transaction. */
	@Query("select d from Decision d join fetch d.transaction left join fetch d.modelVersion where d.id = :id")
	Optional<Decision> findWithTransactionAndModelById(UUID id);

	/** Locks the decision row until the end of the current database transaction. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select d from Decision d where d.id = :id")
	Optional<Decision> lockById(UUID id);

	/** Degraded ORIGINAL decisions since {@code since} whose transaction has no REEVALUATION, oldest first. */
	@Query("""
			select d.id from Decision d
			where d.kind = com.monedasegura.decision.decision.DecisionKind.ORIGINAL and d.degraded = true
			    and d.decidedAt >= :since
			    and not exists (select r.id from Decision r where r.transaction = d.transaction
			        and r.kind = com.monedasegura.decision.decision.DecisionKind.REEVALUATION)
			order by d.decidedAt asc""")
	List<UUID> findDegradedWithoutReevaluation(Instant since, Limit limit);

}
