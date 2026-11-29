package com.monedasegura.decision.rbac;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {

	// Trimmed here, before validation, so surrounding spaces do not fail @Email.
	public LoginRequest {
		email = (email != null) ? email.trim() : null;
	}

}
