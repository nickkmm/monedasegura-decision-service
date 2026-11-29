package com.monedasegura.decision.web;

import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Test-only endpoints for the 403, error-mapping and paging behaviour. Use it with {@code @Import}. */
@TestComponent
@RestController
@RequestMapping("/test-support")
public class TestSupportController {

	@GetMapping("/user-admin")
	@PreAuthorize("hasAuthority('USER_ADMIN')")
	public Map<String, String> userAdmin() {
		return Map.of("result", "ok");
	}

	@GetMapping("/not-found")
	public void notFound() {
		throw new NotFoundException("Thing not found");
	}

	@GetMapping("/conflict")
	public void conflict() {
		throw new ConflictException("Thing is in the wrong state");
	}

	@GetMapping("/business-forbidden")
	public void businessForbidden() {
		throw new BusinessForbiddenException("Cannot approve your own version");
	}

	@GetMapping("/idempotency-key-reused")
	public void idempotencyKeyReused() {
		throw new IdempotencyKeyReusedException("Idempotency-Key already used with a different body");
	}

	@GetMapping("/page")
	public PageResponse<String> page(@Valid PageParams paging) {
		return new PageResponse<>(paging.page(), paging.size(), 0, List.of());
	}

}
