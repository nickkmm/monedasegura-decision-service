package com.monedasegura.decision.rule;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface RuleVersionRepository extends JpaRepository<RuleVersion, UUID> {

	@Query("SELECT v FROM RuleVersion v JOIN FETCH v.rule WHERE v.status IN :statuses")
	List<RuleVersion> findWithRuleByStatusIn(Collection<RuleStatus> statuses);

	@Query("""
			SELECT v FROM RuleVersion v JOIN FETCH v.createdBy LEFT JOIN FETCH v.approvedBy
			ORDER BY v.version DESC
			""")
	List<RuleVersion> findAllWithUsers();

	@Query("""
			SELECT v FROM RuleVersion v JOIN FETCH v.createdBy LEFT JOIN FETCH v.approvedBy
			WHERE v.rule.id = :ruleId ORDER BY v.version DESC
			""")
	List<RuleVersion> findWithUsersByRuleId(UUID ruleId);

	@Query("""
			SELECT v FROM RuleVersion v JOIN FETCH v.createdBy LEFT JOIN FETCH v.approvedBy
			WHERE v.rule.id = :ruleId AND v.version = :version
			""")
	Optional<RuleVersion> findWithUsersByRuleIdAndVersion(UUID ruleId, int version);

	@Query("SELECT COALESCE(MAX(v.version), 0) FROM RuleVersion v WHERE v.rule.id = :ruleId")
	int maxVersion(UUID ruleId);

	List<RuleVersion> findByRuleIdAndStatus(UUID ruleId, RuleStatus status);

}
