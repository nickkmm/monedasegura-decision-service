package com.monedasegura.decision.rbac;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface RolePermissionRepository extends JpaRepository<RolePermission, UUID> {

	@Query("SELECT DISTINCT rp.permission.code FROM RolePermission rp WHERE rp.role.code IN :roleCodes")
	List<PermissionCode> findPermissionCodesByRoleCodes(Collection<RoleCode> roleCodes);

}
