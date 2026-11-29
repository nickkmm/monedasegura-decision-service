package com.monedasegura.decision.rbac;

import java.util.UUID;

/** The contract's {@code UserRef}: who did something, without the rest of the user. */
public record UserRef(UUID id, String fullName) {

	public static UserRef of(AppUser user) {
		return new UserRef(user.getId(), user.getFullName());
	}

}
