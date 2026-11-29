package com.monedasegura.decision.cases;

import com.monedasegura.decision.decision.Verdict;
import com.monedasegura.decision.rbac.CurrentUser;
import com.monedasegura.decision.transaction.ScenarioAccess;
import com.monedasegura.decision.web.PageParams;
import com.monedasegura.decision.web.PageResponse;
import jakarta.validation.Valid;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class CaseController {

	private static final Set<CaseStatus> DEFAULT_STATUSES = EnumSet.of(CaseStatus.OPEN, CaseStatus.IN_REVIEW);

	private final CaseService service;

	public CaseController(CaseService service) {
		this.service = service;
	}

	@GetMapping("/cases")
	@PreAuthorize("hasAuthority('CASE_READ')")
	public PageResponse<CaseSummaryResponse> list(@RequestParam(required = false) List<CaseStatus> status,
			@RequestParam(required = false) Verdict verdict,
			@RequestParam(defaultValue = "false") boolean assignedToMe, @Valid PageParams page) {
		Set<CaseStatus> statuses = (status == null || status.isEmpty()) ? DEFAULT_STATUSES : EnumSet.copyOf(status);
		Set<Verdict> verdicts = (verdict == null) ? EnumSet.allOf(Verdict.class) : EnumSet.of(verdict);
		return service.queue(statuses, verdicts, assignedToMe, CurrentUser.id(), page);
	}

	@GetMapping("/cases/{caseId}")
	@PreAuthorize("hasAuthority('CASE_READ')")
	public CaseDetailResponse get(@PathVariable UUID caseId, Authentication authentication) {
		CaseDetailResponse detail = service.detail(caseId);
		return ScenarioAccess.canSee(authentication) ? detail : detail.withoutScenario();
	}

	@PostMapping("/cases/{caseId}/take")
	@PreAuthorize("hasAuthority('CASE_RESOLVE')")
	public CaseSummaryResponse take(@PathVariable UUID caseId) {
		return service.take(caseId, CurrentUser.id());
	}

	@PostMapping("/cases/{caseId}/resolve")
	@PreAuthorize("hasAuthority('CASE_RESOLVE')")
	public CaseSummaryResponse resolve(@PathVariable UUID caseId, @Valid @RequestBody ResolveCaseRequest request) {
		return service.resolve(caseId, request, CurrentUser.id());
	}

}
