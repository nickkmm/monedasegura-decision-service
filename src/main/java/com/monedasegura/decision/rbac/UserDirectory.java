package com.monedasegura.decision.rbac;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Builds the contract's {@code User}, so login and {@code /me} return the same shape. */
@Service
public class UserDirectory {

	private final AppUserRepository users;

	private final UserRoleRepository userRoles;

	private final RolePermissionRepository rolePermissions;

	public UserDirectory(AppUserRepository users, UserRoleRepository userRoles,
			RolePermissionRepository rolePermissions) {
		this.users = users;
		this.userRoles = userRoles;
		this.rolePermissions = rolePermissions;
	}

	@Transactional(readOnly = true)
	public Optional<UserResponse> findById(UUID id) {
		return users.findById(id).map(this::describe);
	}

	/** Roles sorted by code; permissions are the sorted, de-duplicated union over those roles. */
	@Transactional(readOnly = true)
	public UserResponse describe(AppUser user) {
		List<RoleCode> roles = userRoles.findRoleCodesByUserId(user.getId())
			.stream()
			.distinct()
			.sorted(Comparator.comparing(Enum::name))
			.toList();
		List<PermissionCode> permissions = roles.isEmpty() ? List.of()
				: rolePermissions.findPermissionCodesByRoleCodes(roles)
					.stream()
					.distinct()
					.sorted(Comparator.comparing(Enum::name))
					.toList();
		return new UserResponse(user.getId(), user.getFullName(), user.getEmail(), user.isActive(), roles,
				permissions);
	}

}
