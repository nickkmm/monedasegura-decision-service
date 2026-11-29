package com.monedasegura.decision.rbac;

import com.monedasegura.decision.security.JwtTokenIssuer;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates users and mints tokens with the production issuer. Use it with {@code @Import(TestAuth.class)}; test a
 * 403 path with a user whose roles lack the permission.
 */
@TestComponent
public class TestAuth {

	public static final String PASSWORD = "test-password-123";

	private final AppUserRepository users;

	private final RoleRepository roles;

	private final UserRoleRepository userRoles;

	private final PasswordEncoder passwordEncoder;

	private final UserDirectory directory;

	private final JwtTokenIssuer tokenIssuer;

	public TestAuth(AppUserRepository users, RoleRepository roles, UserRoleRepository userRoles,
			PasswordEncoder passwordEncoder, UserDirectory directory, JwtTokenIssuer tokenIssuer) {
		this.users = users;
		this.roles = roles;
		this.userRoles = userRoles;
		this.passwordEncoder = passwordEncoder;
		this.directory = directory;
		this.tokenIssuer = tokenIssuer;
	}

	/** An active user with a unique email, {@link #PASSWORD} and the given roles, plus a valid token. */
	public TestUser createUser(RoleCode... roleCodes) {
		return createUser("user-" + UUID.randomUUID() + "@example.co", true, roleCodes);
	}

	@Transactional
	public TestUser createUser(String email, boolean active, RoleCode... roleCodes) {
		AppUser user = new AppUser();
		user.setFullName("Test User");
		user.setEmail(email.toLowerCase(Locale.ROOT));
		user.setPasswordHash(passwordEncoder.encode(PASSWORD));
		user.setActive(active);
		users.save(user);
		for (RoleCode code : roleCodes) {
			UserRole userRole = new UserRole();
			userRole.setUser(user);
			userRole.setRole(roles.findByCode(code).orElseThrow());
			userRoles.save(userRole);
		}
		return new TestUser(user.getId(), user.getEmail(), bearer(user.getId()));
	}

	/** {@code "Bearer <token>"} for a token issued now with the configured lifetime. */
	public String bearer(UUID userId) {
		return "Bearer " + tokenIssuer.issue(describe(userId)).value();
	}

	/** {@code "Bearer <token>"} for a token with a custom lifetime, for example one already expired. */
	public String bearer(UUID userId, Instant issuedAt, Instant expiresAt) {
		return "Bearer " + tokenIssuer.issue(describe(userId), issuedAt, expiresAt).value();
	}

	private UserResponse describe(UUID userId) {
		return directory.findById(userId).orElseThrow();
	}

	public record TestUser(UUID id, String email, String authorization) {
	}

}
