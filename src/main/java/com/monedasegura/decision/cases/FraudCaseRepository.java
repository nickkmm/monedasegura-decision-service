package com.monedasegura.decision.cases;

import com.monedasegura.decision.decision.Verdict;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface FraudCaseRepository extends JpaRepository<FraudCase, UUID> {

	Optional<FraudCase> findByDecisionId(UUID decisionId);

	/** Whether any decision of the transaction, ORIGINAL or REEVALUATION, has a case. */
	boolean existsByDecisionTransactionId(UUID transactionId);

	/**
	 * The case queue: BLOCK first, then the highest score (unscored last), then the oldest, with the id as the final
	 * tie-breaker so pages are stable. With {@code mine}, only the cases assigned to {@code me}.
	 */
	@Query(value = """
			SELECT c FROM FraudCase c JOIN FETCH c.decision d JOIN FETCH d.transaction t JOIN FETCH t.customer
			LEFT JOIN FETCH c.assignedTo a
			WHERE c.status IN :statuses AND d.verdict IN :verdicts AND (:mine = false OR a.id = :me)
			ORDER BY CASE WHEN d.verdict = com.monedasegura.decision.decision.Verdict.BLOCK THEN 0 ELSE 1 END,
			    d.score DESC NULLS LAST, c.openedAt ASC, c.id ASC
			""", countQuery = """
			SELECT count(c) FROM FraudCase c JOIN c.decision d LEFT JOIN c.assignedTo a
			WHERE c.status IN :statuses AND d.verdict IN :verdicts AND (:mine = false OR a.id = :me)
			""")
	Page<FraudCase> findQueue(Collection<CaseStatus> statuses, Collection<Verdict> verdicts, boolean mine, UUID me,
			Pageable pageable);

	/** The case with everything a {@link CaseSummaryResponse} reads. */
	@Query("""
			SELECT c FROM FraudCase c JOIN FETCH c.decision d JOIN FETCH d.transaction t JOIN FETCH t.customer
			LEFT JOIN FETCH c.assignedTo
			WHERE c.id = :id
			""")
	Optional<FraudCase> findWithDetailsById(UUID id);

	/** {@code OPEN → IN_REVIEW}, assigned to {@code me}. Returns 0 if the case is not OPEN. */
	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query(value = """
			UPDATE fraud_case SET status = 'IN_REVIEW', assigned_to_id = :me
			WHERE id = :id AND status = 'OPEN'
			""", nativeQuery = true)
	int take(UUID id, UUID me);

	/** {@code IN_REVIEW → RESOLVED}. Returns 0 unless the case is IN_REVIEW and assigned to {@code me}. */
	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("""
			UPDATE FraudCase c
			SET c.status = com.monedasegura.decision.cases.CaseStatus.RESOLVED, c.label = :label, c.notes = :notes,
			    c.resolvedAt = :resolvedAt
			WHERE c.id = :id AND c.status = com.monedasegura.decision.cases.CaseStatus.IN_REVIEW
			    AND c.assignedTo.id = :me
			""")
	int resolve(UUID id, UUID me, CaseLabel label, String notes, Instant resolvedAt);

	/**
	 * Every RESOLVED case's label with the features of its transaction's ORIGINAL decision (even when the case points
	 * at a REEVALUATION), in one query.
	 */
	@Query("""
			SELECT new com.monedasegura.decision.cases.ResolvedLabel(c.label, o.featuresJson)
			FROM FraudCase c JOIN c.decision d
			JOIN Decision o ON o.transaction = d.transaction
			    AND o.kind = com.monedasegura.decision.decision.DecisionKind.ORIGINAL
			WHERE c.status = com.monedasegura.decision.cases.CaseStatus.RESOLVED
			ORDER BY c.resolvedAt, c.id
			""")
	List<ResolvedLabel> findResolvedLabels();

	long countByStatusAndResolvedAtAfter(CaseStatus status, Instant after);

	long countByStatusIn(Collection<CaseStatus> statuses);

}
