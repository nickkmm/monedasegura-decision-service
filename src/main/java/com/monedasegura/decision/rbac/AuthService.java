package com.monedasegura.decision.rbac;

import com.monedasegura.decision.security.JwtTokenIssuer;
import com.monedasegura.decision.security.JwtTokenIssuer.IssuedToken;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

	static final String INVALID_CREDENTIALS = "Invalid email or password";

	private final AppUserRepository users;

	private final UserDirectory directory;

	private final PasswordEncoder passwordEncoder;

	private final JwtTokenIssuer tokenIssuer;

	// Compared against when there is no account to check, so the response time does not reveal whether it exists.
	private final String dummyHash;

	public AuthService(AppUserRepository users, UserDirectory directory, PasswordEncoder passwordEncoder,
			JwtTokenIssuer tokenIssuer) {
		this.users = users;
		this.directory = directory;
		this.passwordEncoder = passwordEncoder;
		this.tokenIssuer = tokenIssuer;
		this.dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());
	}

	/** Unknown email, inactive user and wrong password all fail the same way. */
	@Transactional(readOnly = true)
	public LoginResponse login(LoginRequest request) {
		String email = request.email().trim().toLowerCase(Locale.ROOT);
		Optional<AppUser> found = users.findByEmail(email);
		if (found.isEmpty() || !found.get().isActive()) {
			passwordEncoder.matches(request.password(), dummyHash);
			throw new BadCredentialsException(INVALID_CREDENTIALS);
		}
		AppUser user = found.get();
		if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
			throw new BadCredentialsException(INVALID_CREDENTIALS);
		}
		UserResponse described = directory.describe(user);
		IssuedToken token = tokenIssuer.issue(described);
		return new LoginResponse(token.value(), LoginResponse.BEARER, token.expiresAt(), described);
	}

}
