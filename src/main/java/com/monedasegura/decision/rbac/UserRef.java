package com.monedasegura.decision.rbac;

import java.util.UUID;

/** The contract's {@code UserRef}: who created, approved or was assigned something. */
public record UserRef(UUID id, String fullName) {

	public static UserRef of(AppUser user) {
		return (user != null) ? new UserRef(user.getId(), user.getFullName()) : null;
	}

}
