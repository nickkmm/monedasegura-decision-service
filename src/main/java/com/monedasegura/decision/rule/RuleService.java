package com.monedasegura.decision.rule;

import com.monedasegura.decision.rbac.AppUserRepository;
import com.monedasegura.decision.rbac.UserRef;
import com.monedasegura.decision.web.BusinessForbiddenException;
import com.monedasegura.decision.web.ConflictException;
import com.monedasegura.decision.web.FieldValidationException;
import com.monedasegura.decision.web.NotFoundException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * The rule lifecycle of model.md §6. Every change locks the rule row first, so version numbering and state checks
 * run one at a time per rule, and invalidates {@link ActiveRuleCache} once its transaction commits.
 */
@Service
public class RuleService {

	static final String CODE_TAKEN = "A rule with this code already exists";

	private final RuleRepository rules;

	private final RuleVersionRepository versions;

	private final AppUserRepository users;

	private final ConditionValidator validator;

	private final ActiveRuleCache cache;

	private final JdbcClient jdbc;

	public RuleService(RuleRepository rules, RuleVersionRepository versions, AppUserRepository users,
			ConditionValidator validator, ActiveRuleCache cache, JdbcClient jdbc) {
		this.rules = rules;
		this.versions = versions;
		this.users = users;
		this.validator = validator;
		this.cache = cache;
		this.jdbc = jdbc;
	}

	@Transactional(readOnly = true)
	public List<RuleSummaryResponse> list() {
		Map<UUID, List<RuleVersion>> byRule = versions.findAllWithUsers()
			.stream()
			.collect(Collectors.groupingBy(version -> version.getRule().getId()));
		List<Rule> all = rules.findAllByOrderByCodeAsc();
		List<RuleVersion> shown = new ArrayList<>();
		for (Rule rule : all) {
			List<RuleVersion> ruleVersions = byRule.getOrDefault(rule.getId(), List.of());
			if (!ruleVersions.isEmpty()) {
				shown.add(ruleVersions.get(0));
			}
			ruleVersions.stream().filter(RuleService::isActive).findFirst().ifPresent(shown::add);
		}
		Map<UUID, ShadowStats> stats = shadowStats(shown);
		return all.stream().map(rule -> {
			List<RuleVersion> ruleVersions = byRule.getOrDefault(rule.getId(), List.of());
			return new RuleSummaryResponse(rule.getId(), rule.getCode(), rule.getName(), rule.getDescription(),
					active(ruleVersions, stats), latest(ruleVersions, stats));
		}).toList();
	}

	@Transactional(readOnly = true)
	public RuleDetailResponse get(UUID ruleId) {
		return detail(rules.findById(ruleId).orElseThrow(RuleService::ruleNotFound));
	}

	@Transactional(readOnly = true)
	public RuleVersionResponse getVersion(UUID ruleId, int number) {
		rules.findById(ruleId).orElseThrow(RuleService::ruleNotFound);
		return describe(versions.findWithUsersByRuleIdAndVersion(ruleId, number)
			.orElseThrow(RuleService::versionNotFound));
	}

	@Transactional
	public RuleDetailResponse create(RuleInput input, UUID callerId) {
		Map<String, Object> condition = validCondition(input.condition());
		if (rules.existsByCode(input.code())) {
			throw new ConflictException(CODE_TAKEN);
		}
		Rule rule = new Rule();
		rule.setCode(input.code());
		rule.setName(input.name());
		rule.setDescription(input.description());
		// Flushed here so a concurrent insert of the same code hits the unique index inside this try.
		try {
			rules.saveAndFlush(rule);
		}
		catch (DataIntegrityViolationException ex) {
			throw new ConflictException(CODE_TAKEN);
		}
		saveDraft(rule, 1, condition, input.action(), callerId);
		invalidateAfterCommit();
		return detail(rule);
	}

	@Transactional
	public RuleVersionResponse createVersion(UUID ruleId, RuleVersionInput input, UUID callerId) {
		Rule rule = rules.findForUpdate(ruleId).orElseThrow(RuleService::ruleNotFound);
		Map<String, Object> condition = validCondition(input.condition());
		RuleVersion version = saveDraft(rule, versions.maxVersion(ruleId) + 1, condition, input.action(), callerId);
		invalidateAfterCommit();
		return describe(version);
	}

	/** The editor becomes the version's author, so the two-step check in approve applies to whoever wrote it. */
	@Transactional
	public RuleVersionResponse update(UUID ruleId, int number, RuleVersionInput input, UUID callerId) {
		RuleVersion version = locked(ruleId, number);
		requireStatus(version, RuleStatus.DRAFT, "Only a DRAFT version can be edited");
		version.setConditionJson(validCondition(input.condition()));
		version.setAction(input.action());
		version.setCreatedBy(users.findById(callerId).orElseThrow());
		version.setBacktestJson(null);
		invalidateAfterCommit();
		return describe(version);
	}

	/** The contract lists no 400 here, so a stored condition that no longer validates is a 409. */
	@Transactional
	public RuleVersionResponse shadow(UUID ruleId, int number) {
		RuleVersion version = locked(ruleId, number);
		requireStatus(version, RuleStatus.DRAFT, "Only a DRAFT version can start shadow mode");
		List<ConditionError> errors = validator.validate(version.getConditionJson());
		if (!errors.isEmpty()) {
			ConditionError first = errors.get(0);
			throw new ConflictException(
					"The stored condition is no longer valid: " + first.field() + " " + first.message());
		}
		version.setStatus(RuleStatus.SHADOW);
		invalidateAfterCommit();
		return describe(version);
	}

	@Transactional
	public RuleVersionResponse submit(UUID ruleId, int number) {
		RuleVersion version = locked(ruleId, number);
		requireStatus(version, RuleStatus.SHADOW, "Only a SHADOW version can be submitted for approval");
		List<String> missing = new ArrayList<>();
		if (!shadowStats(List.of(version)).containsKey(version.getId())) {
			missing.add("no shadow results");
		}
		if (version.getBacktestJson() == null) {
			missing.add("no backtest");
		}
		if (!missing.isEmpty()) {
			throw new ConflictException("The version cannot be submitted: " + String.join(" and ", missing));
		}
		version.setStatus(RuleStatus.PENDING_APPROVAL);
		version.setRejectionReason(null);
		invalidateAfterCommit();
		return describe(version);
	}

	/** Checks the state (409) before self-approval (403), and both before any write. */
	@Transactional
	public RuleVersionResponse approve(UUID ruleId, int number, UUID callerId) {
		RuleVersion version = locked(ruleId, number);
		requireStatus(version, RuleStatus.PENDING_APPROVAL, "Only a PENDING_APPROVAL version can be approved");
		if (version.getCreatedBy().getId().equals(callerId)) {
			throw new BusinessForbiddenException("You cannot approve a rule version you created");
		}
		for (RuleVersion previous : versions.findByRuleIdAndStatus(ruleId, RuleStatus.ACTIVE)) {
			previous.setStatus(RuleStatus.RETIRED);
		}
		version.setStatus(RuleStatus.ACTIVE);
		version.setApprovedBy(users.findById(callerId).orElseThrow());
		version.setApprovedAt(Instant.now());
		invalidateAfterCommit();
		return describe(version);
	}

	@Transactional
	public RuleVersionResponse reject(UUID ruleId, int number, String reason) {
		RuleVersion version = locked(ruleId, number);
		requireStatus(version, RuleStatus.PENDING_APPROVAL, "Only a PENDING_APPROVAL version can be rejected");
		version.setStatus(RuleStatus.DRAFT);
		version.setRejectionReason(reason);
		invalidateAfterCommit();
		return describe(version);
	}

	private RuleVersion locked(UUID ruleId, int number) {
		rules.findForUpdate(ruleId).orElseThrow(RuleService::ruleNotFound);
		return versions.findWithUsersByRuleIdAndVersion(ruleId, number).orElseThrow(RuleService::versionNotFound);
	}

	private RuleVersion saveDraft(Rule rule, int number, Map<String, Object> condition, RuleAction action,
			UUID callerId) {
		RuleVersion version = new RuleVersion();
		version.setRule(rule);
		version.setCreatedBy(users.findById(callerId).orElseThrow());
		version.setVersion(number);
		version.setConditionJson(condition);
		version.setAction(action);
		version.setStatus(RuleStatus.DRAFT);
		return versions.saveAndFlush(version);
	}

	// The validator only accepts an object with an "all" array, so the cast is safe once it reports nothing.
	@SuppressWarnings("unchecked")
	private Map<String, Object> validCondition(Object condition) {
		List<ConditionError> errors = validator.validate(condition);
		if (!errors.isEmpty()) {
			throw new FieldValidationException(errors.stream()
				.map(error -> new FieldValidationException.Item(error.field(), error.message()))
				.toList());
		}
		return (Map<String, Object>) condition;
	}

	private void invalidateAfterCommit() {
		TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
			@Override
			public void afterCommit() {
				cache.invalidate();
			}
		});
	}

	private RuleDetailResponse detail(Rule rule) {
		List<RuleVersion> ruleVersions = versions.findWithUsersByRuleId(rule.getId());
		Map<UUID, ShadowStats> stats = shadowStats(ruleVersions);
		return new RuleDetailResponse(rule.getId(), rule.getCode(), rule.getName(), rule.getDescription(),
				active(ruleVersions, stats), latest(ruleVersions, stats),
				ruleVersions.stream().map(version -> describe(version, stats)).toList());
	}

	/** {@code versions} are newest first. */
	private static RuleVersionResponse active(List<RuleVersion> versions, Map<UUID, ShadowStats> stats) {
		return versions.stream()
			.filter(RuleService::isActive)
			.findFirst()
			.map(version -> describe(version, stats))
			.orElse(null);
	}

	private static RuleVersionResponse latest(List<RuleVersion> versions, Map<UUID, ShadowStats> stats) {
		return versions.isEmpty() ? null : describe(versions.get(0), stats);
	}

	private static boolean isActive(RuleVersion version) {
		return version.getStatus() == RuleStatus.ACTIVE;
	}

	private RuleVersionResponse describe(RuleVersion version) {
		return describe(version, shadowStats(List.of(version)));
	}

	private static RuleVersionResponse describe(RuleVersion version, Map<UUID, ShadowStats> stats) {
		ShadowStats shadowStats = stats.get(version.getId());
		if (shadowStats == null && version.getStatus() == RuleStatus.SHADOW) {
			shadowStats = new ShadowStats(version.getCreatedAt(), 0, 0, 0);
		}
		return new RuleVersionResponse(version.getRule().getId(), version.getVersion(), version.getConditionJson(),
				version.getAction(), version.getStatus(), UserRef.of(version.getCreatedBy()), version.getCreatedAt(),
				UserRef.of(version.getApprovedBy()), version.getApprovedAt(), version.getRejectionReason(),
				shadowStats, version.getBacktestJson());
	}

	/**
	 * One grouped query over the shadow hits of the given versions; a version without shadow hits is absent. A
	 * verdict change is a matched hit whose action is more severe than the decision's verdict.
	 */
	private Map<UUID, ShadowStats> shadowStats(Collection<RuleVersion> ruleVersions) {
		if (ruleVersions.isEmpty()) {
			return Map.of();
		}
		List<UUID> ids = ruleVersions.stream().map(RuleVersion::getId).distinct().toList();
		Map<UUID, ShadowStats> stats = new HashMap<>();
		jdbc.sql("""
				SELECT h.rule_version_id,
				       MIN(d.decided_at) AS since,
				       COUNT(*) AS evaluated,
				       COUNT(*) FILTER (WHERE h.matched) AS matched,
				       COUNT(*) FILTER (WHERE h.matched
				                          AND CASE v.action WHEN 'BLOCK' THEN 2 ELSE 1 END
				                            > CASE d.verdict WHEN 'BLOCK' THEN 2 WHEN 'REVIEW' THEN 1 ELSE 0 END)
				           AS verdict_changes
				FROM decision_rule_hit h
				JOIN decision d ON d.id = h.decision_id
				JOIN rule_version v ON v.id = h.rule_version_id
				WHERE h.shadow AND h.rule_version_id IN (:ids)
				GROUP BY h.rule_version_id
				""")
			.param("ids", ids)
			.query((rs, row) -> stats.put(rs.getObject("rule_version_id", UUID.class),
					new ShadowStats(rs.getObject("since", OffsetDateTime.class).toInstant(), rs.getLong("evaluated"),
							rs.getLong("matched"), rs.getLong("verdict_changes"))))
			.list();
		return stats;
	}

	private static NotFoundException ruleNotFound() {
		return new NotFoundException("Rule not found");
	}

	private static NotFoundException versionNotFound() {
		return new NotFoundException("Rule version not found");
	}

	private static void requireStatus(RuleVersion version, RuleStatus expected, String message) {
		if (version.getStatus() != expected) {
			throw new ConflictException(message + "; this one is " + version.getStatus());
		}
	}

}
