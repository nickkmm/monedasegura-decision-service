package com.monedasegura.decision.transaction;

import com.monedasegura.decision.decision.DecisionPipeline;
import com.monedasegura.decision.decision.Submission;
import com.monedasegura.decision.decision.TransactionQueries;
import com.monedasegura.decision.rbac.PermissionCode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TransactionController {

	private final DecisionPipeline pipeline;

	private final TransactionQueries queries;

	public TransactionController(DecisionPipeline pipeline, TransactionQueries queries) {
		this.pipeline = pipeline;
		this.queries = queries;
	}

	// The body never carries ground truth: a transaction submitted here is SIMULATOR / NORMAL.
	@PostMapping("/transactions")
	@PreAuthorize("hasAuthority('SIMULATOR_RUN')")
	public ResponseEntity<TransactionResult> submit(
			@RequestHeader("Idempotency-Key") @Size(min = 8, max = 64) String idempotencyKey,
			@Valid @RequestBody TransactionInput input, Authentication authentication) {
		Submission submission = pipeline.submit(input.toCommand(TransactionSource.SIMULATOR, Scenario.NORMAL),
				idempotencyKey);
		TransactionResult result = canSeeScenario(authentication) ? submission.result()
				: submission.result().withoutScenario();
		return ResponseEntity.status(submission.replay() ? HttpStatus.OK : HttpStatus.CREATED).body(result);
	}

	@GetMapping("/transactions/{transactionId}")
	@PreAuthorize("hasAuthority('CASE_READ')")
	public TransactionDetail get(@PathVariable UUID transactionId, Authentication authentication) {
		TransactionDetail detail = queries.detail(transactionId);
		return canSeeScenario(authentication) ? detail : detail.withoutScenario();
	}

	// scenario is ground truth, only for measuring: returned to DASHBOARD_READ holders and omitted otherwise.
	private static boolean canSeeScenario(Authentication authentication) {
		return authentication.getAuthorities()
			.stream()
			.map(GrantedAuthority::getAuthority)
			.anyMatch(PermissionCode.DASHBOARD_READ.name()::equals);
	}

}
