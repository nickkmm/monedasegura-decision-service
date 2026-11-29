package com.monedasegura.decision.cases;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FraudCaseRepository extends JpaRepository<FraudCase, UUID> {

	Optional<FraudCase> findByDecisionId(UUID decisionId);

	/** Whether any decision of the transaction, ORIGINAL or REEVALUATION, has a case. */
	boolean existsByDecisionTransactionId(UUID transactionId);

}
