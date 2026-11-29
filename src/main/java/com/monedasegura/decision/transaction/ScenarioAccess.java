package com.monedasegura.decision.transaction;

import com.monedasegura.decision.rbac.PermissionCode;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;

/** Who may see a transaction's {@code scenario}. */
public final class ScenarioAccess {

	private ScenarioAccess() {
	}

	// scenario is ground truth, only for measuring: returned to DASHBOARD_READ holders and omitted otherwise.
	public static boolean canSee(Authentication authentication) {
		return authentication.getAuthorities()
			.stream()
			.map(GrantedAuthority::getAuthority)
			.anyMatch(PermissionCode.DASHBOARD_READ.name()::equals);
	}

}
