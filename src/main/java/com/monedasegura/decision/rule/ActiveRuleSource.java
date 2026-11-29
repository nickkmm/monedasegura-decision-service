package com.monedasegura.decision.rule;

import java.util.List;

/**
 * Provides the rule versions to evaluate: every {@code ACTIVE} and {@code SHADOW} version.
 */
public interface ActiveRuleSource {

	List<ActiveRule> rules();

}
