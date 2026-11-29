package com.monedasegura.decision.security;

import com.monedasegura.decision.rbac.UserResponse;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

/**
 * Issues the access tokens. Deactivating a user does not revoke a token issued here: it stays valid until its
 * {@code exp}, because the design is stateless (model.md §4).
 */
@Component
public class JwtTokenIssuer {

	private final JwtEncoder encoder;

	private final JwtProperties properties;

	public JwtTokenIssuer(JwtEncoder encoder, JwtProperties properties) {
		this.encoder = encoder;
		this.properties = properties;
	}

	public IssuedToken issue(UserResponse user) {
		Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
		return issue(user, now, now.plus(properties.ttl()));
	}

	public IssuedToken issue(UserResponse user, Instant issuedAt, Instant expiresAt) {
		JwtClaimsSet claims = JwtClaimsSet.builder()
			.subject(user.id().toString())
			.claim("email", user.email())
			.claim("name", user.fullName())
			.claim("roles", user.roles().stream().map(Enum::name).toList())
			.claim("permissions", user.permissions().stream().map(Enum::name).toList())
			.issuedAt(issuedAt)
			.expiresAt(expiresAt)
			.build();
		JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
		String token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
		return new IssuedToken(token, expiresAt);
	}

	public record IssuedToken(String value, Instant expiresAt) {
	}

}
