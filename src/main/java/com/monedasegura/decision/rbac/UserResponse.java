package com.monedasegura.decision.rbac;

import java.util.List;
import java.util.UUID;

/** The contract's {@code User}: never carries the password hash. */
public record UserResponse(UUID id, String fullName, String email, boolean active, List<RoleCode> roles,
		List<PermissionCode> permissions) {
}
