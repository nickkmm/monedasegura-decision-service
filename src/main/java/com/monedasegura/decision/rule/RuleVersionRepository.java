package com.monedasegura.decision.rule;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RuleVersionRepository extends JpaRepository<RuleVersion, UUID> {
}
