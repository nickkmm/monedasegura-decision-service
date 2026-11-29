package com.monedasegura.decision.rbac;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AppUserRepository extends JpaRepository<AppUser, UUID> {

	Optional<AppUser> findByEmail(String email);

	boolean existsByEmailIgnoreCase(String email);

	// The seeded system users live in this reserved domain and are not people to administer.
	@Query("SELECT u FROM AppUser u WHERE LOWER(u.email) NOT LIKE '%@monedasegura.local'"
			+ " ORDER BY u.fullName, u.email")
	List<AppUser> findAllOutsideSystemDomain();

}
