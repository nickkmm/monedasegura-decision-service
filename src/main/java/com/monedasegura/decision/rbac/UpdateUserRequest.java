package com.monedasegura.decision.rbac;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/** Absent fields are left as they are; at least one must be present. */
public record UpdateUserRequest(@Size(min = 1) List<@NotNull RoleCode> roles, Boolean active) {

	@AssertTrue(message = "at least one of roles or active is required")
	public boolean isAnyChange() {
		return roles != null || active != null;
	}

}
