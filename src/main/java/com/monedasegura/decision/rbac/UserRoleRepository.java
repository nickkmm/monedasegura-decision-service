package com.monedasegura.decision.rbac;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface UserRoleRepository extends JpaRepository<UserRole, UUID> {

	@Query("SELECT ur.role.code FROM UserRole ur WHERE ur.user.id = :userId")
	List<RoleCode> findRoleCodesByUserId(UUID userId);

	List<UserRole> findByUserId(UUID userId);

}
