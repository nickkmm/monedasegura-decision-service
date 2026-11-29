package com.monedasegura.decision.rule;

import com.monedasegura.decision.rbac.CurrentUser;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class RuleController {

	private final RuleService service;

	private final BacktestService backtests;

	public RuleController(RuleService service, BacktestService backtests) {
		this.service = service;
		this.backtests = backtests;
	}

	@GetMapping("/rules")
	@PreAuthorize("hasAuthority('RULE_READ')")
	public List<RuleSummaryResponse> list() {
		return service.list();
	}

	@PostMapping("/rules")
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasAuthority('RULE_WRITE')")
	public RuleDetailResponse create(@Valid @RequestBody RuleInput input) {
		return service.create(input, CurrentUser.id());
	}

	@GetMapping("/rules/{ruleId}")
	@PreAuthorize("hasAuthority('RULE_READ')")
	public RuleDetailResponse get(@PathVariable UUID ruleId) {
		return service.get(ruleId);
	}

	@PostMapping("/rules/{ruleId}/versions")
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasAuthority('RULE_WRITE')")
	public RuleVersionResponse createVersion(@PathVariable UUID ruleId, @Valid @RequestBody RuleVersionInput input) {
		return service.createVersion(ruleId, input, CurrentUser.id());
	}

	@GetMapping("/rules/{ruleId}/versions/{version}")
	@PreAuthorize("hasAuthority('RULE_READ')")
	public RuleVersionResponse getVersion(@PathVariable UUID ruleId, @PathVariable int version) {
		return service.getVersion(ruleId, version);
	}

	@PatchMapping("/rules/{ruleId}/versions/{version}")
	@PreAuthorize("hasAuthority('RULE_WRITE')")
	public RuleVersionResponse update(@PathVariable UUID ruleId, @PathVariable int version,
			@Valid @RequestBody RuleVersionInput input) {
		return service.update(ruleId, version, input, CurrentUser.id());
	}

	@PostMapping("/rules/{ruleId}/versions/{version}/shadow")
	@PreAuthorize("hasAuthority('RULE_WRITE')")
	public RuleVersionResponse shadow(@PathVariable UUID ruleId, @PathVariable int version) {
		return service.shadow(ruleId, version);
	}

	@PostMapping("/rules/{ruleId}/versions/{version}/backtest")
	@PreAuthorize("hasAuthority('RULE_WRITE')")
	public Backtest backtest(@PathVariable UUID ruleId, @PathVariable int version) {
		return backtests.run(ruleId, version);
	}

	@PostMapping("/rules/{ruleId}/versions/{version}/submit")
	@PreAuthorize("hasAuthority('RULE_WRITE')")
	public RuleVersionResponse submit(@PathVariable UUID ruleId, @PathVariable int version) {
		return service.submit(ruleId, version);
	}

	@PostMapping("/rules/{ruleId}/versions/{version}/approve")
	@PreAuthorize("hasAuthority('RULE_APPROVE')")
	public RuleVersionResponse approve(@PathVariable UUID ruleId, @PathVariable int version) {
		return service.approve(ruleId, version, CurrentUser.id());
	}

	@PostMapping("/rules/{ruleId}/versions/{version}/reject")
	@PreAuthorize("hasAuthority('RULE_APPROVE')")
	public RuleVersionResponse reject(@PathVariable UUID ruleId, @PathVariable int version,
			@Valid @RequestBody RejectRequest request) {
		return service.reject(ruleId, version, request.reason());
	}

}
