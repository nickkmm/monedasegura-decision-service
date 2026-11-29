package com.monedasegura.decision.rbac;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

/** The password is capped at 72 UTF-8 bytes, the most BCrypt reads; Spring's encoder rejects longer ones. */
public record CreateUserRequest(@NotBlank @Size(max = 120) String fullName,
		@NotBlank @Email @Size(max = 160) @Pattern(regexp = "(?i)(?!.*@monedasegura\\.local$).*",
				message = "must not be in the reserved monedasegura.local domain") String email,
		@NotBlank @Size(min = 10) @MaxUtf8Bytes(72) String password,
		@NotNull @Size(min = 1) List<@NotNull RoleCode> roles) {

	// Trimmed here, before validation, so surrounding spaces do not fail @Email.
	public CreateUserRequest {
		email = (email != null) ? email.trim() : null;
	}

}
