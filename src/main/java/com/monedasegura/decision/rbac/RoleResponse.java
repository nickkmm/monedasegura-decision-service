package com.monedasegura.decision.rbac;

import java.util.List;

/** The contract's {@code Role}. */
public record RoleResponse(RoleCode code, String name, List<PermissionCode> permissions) {
}
