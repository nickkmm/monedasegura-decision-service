package com.monedasegura.decision.cases;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FraudCaseRepository extends JpaRepository<FraudCase, UUID> {

	Optional<FraudCase> findByDecisionId(UUID decisionId);

}
