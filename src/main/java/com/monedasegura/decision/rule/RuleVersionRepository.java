package com.monedasegura.decision.rule;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface RuleVersionRepository extends JpaRepository<RuleVersion, UUID> {

	@Query("SELECT v FROM RuleVersion v JOIN FETCH v.rule WHERE v.status IN :statuses")
	List<RuleVersion> findWithRuleByStatusIn(Collection<RuleStatus> statuses);

}
