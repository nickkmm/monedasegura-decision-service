package com.monedasegura.decision.rbac;

import jakarta.validation.Valid;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AuthController {

	private final AuthService authService;

	private final UserDirectory directory;

	public AuthController(AuthService authService, UserDirectory directory) {
		this.authService = authService;
		this.directory = directory;
	}

	@PostMapping("/auth/login")
	public LoginResponse login(@Valid @RequestBody LoginRequest request) {
		return authService.login(request);
	}

	// A token whose user was deleted no longer identifies a valid principal.
	@GetMapping("/me")
	public UserResponse me() {
		return directory.findById(CurrentUser.id())
			.orElseThrow(() -> new BadCredentialsException("The token does not identify an existing user"));
	}

}
