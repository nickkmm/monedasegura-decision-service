package com.monedasegura.decision.rule;

import java.time.Duration;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Holds the evaluable rule versions loaded from Postgres. It reloads on the first call after
 * {@link #invalidate()} and whenever the snapshot is older than 30 s, so rule changes need no redeploy.
 * Code that changes a rule version's status must call {@link #invalidate()}.
 */
@Component
public class ActiveRuleCache implements ActiveRuleSource {

	private static final List<RuleStatus> EVALUABLE = List.of(RuleStatus.ACTIVE, RuleStatus.SHADOW);

	private static final long MAX_AGE_NANOS = Duration.ofSeconds(30).toNanos();

	private final RuleVersionRepository versions;

	private final TransactionTemplate readOnly;

	private volatile Snapshot snapshot;

	public ActiveRuleCache(RuleVersionRepository versions, PlatformTransactionManager transactionManager) {
		this.versions = versions;
		this.readOnly = new TransactionTemplate(transactionManager);
		this.readOnly.setReadOnly(true);
	}

	@Override
	public List<ActiveRule> rules() {
		Snapshot current = snapshot;
		if (current == null || current.isStale()) {
			current = reload();
		}
		return current.rules();
	}

	public synchronized void invalidate() {
		snapshot = null;
	}

	private synchronized Snapshot reload() {
		Snapshot current = snapshot;
		if (current != null && !current.isStale()) {
			return current;
		}
		List<ActiveRule> rules = readOnly.execute(status -> versions.findWithRuleByStatusIn(EVALUABLE)
			.stream()
			.map(ActiveRuleCache::activeRule)
			.toList());
		current = new Snapshot(rules, System.nanoTime());
		snapshot = current;
		return current;
	}

	private static ActiveRule activeRule(RuleVersion version) {
		return new ActiveRule(version.getId(), version.getRule().getId(), version.getRule().getCode(),
				version.getVersion(), version.getAction(), version.getStatus(),
				ConditionSet.from(version.getConditionJson()));
	}

	private record Snapshot(List<ActiveRule> rules, long loadedAtNanos) {

		boolean isStale() {
			return System.nanoTime() - loadedAtNanos > MAX_AGE_NANOS;
		}

	}

}
