package com.monedasegura.decision.decision;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface DecisionRuleHitRepository extends JpaRepository<DecisionRuleHit, UUID> {

	@Query("SELECT h FROM DecisionRuleHit h JOIN FETCH h.ruleVersion v JOIN FETCH v.rule r "
			+ "WHERE h.decision.id = :decisionId ORDER BY r.code, v.version")
	List<DecisionRuleHit> findWithRuleByDecisionId(UUID decisionId);

}
