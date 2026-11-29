package com.monedasegura.decision.decision;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DecisionRuleHitRepository extends JpaRepository<DecisionRuleHit, UUID> {
}
