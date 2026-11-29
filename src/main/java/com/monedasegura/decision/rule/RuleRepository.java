package com.monedasegura.decision.rule;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface RuleRepository extends JpaRepository<Rule, UUID> {

	Optional<Rule> findByCode(String code);

	boolean existsByCode(String code);

	List<Rule> findAllByOrderByCodeAsc();

	/** Locks the rule row until the transaction ends, so changes to its versions run one at a time. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT r FROM Rule r WHERE r.id = :id")
	Optional<Rule> findForUpdate(UUID id);

}
