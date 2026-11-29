package com.monedasegura.decision.rbac;

import java.time.Instant;

public record LoginResponse(String accessToken, String tokenType, Instant expiresAt, UserResponse user) {

	public static final String BEARER = "Bearer";

}
