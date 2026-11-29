package com.monedasegura.decision.decision;

import com.monedasegura.decision.rule.RuleVersion;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "decision_rule_hit")
public class DecisionRuleHit {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "decision_id", nullable = false)
	private Decision decision;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "rule_version_id", nullable = false)
	private RuleVersion ruleVersion;

	@Column(name = "matched", nullable = false)
	private boolean matched;

	@Column(name = "shadow", nullable = false)
	private boolean shadow;

	public UUID getId() {
		return id;
	}

	public Decision getDecision() {
		return decision;
	}

	public void setDecision(Decision decision) {
		this.decision = decision;
	}

	public RuleVersion getRuleVersion() {
		return ruleVersion;
	}

	public void setRuleVersion(RuleVersion ruleVersion) {
		this.ruleVersion = ruleVersion;
	}

	public boolean isMatched() {
		return matched;
	}

	public void setMatched(boolean matched) {
		this.matched = matched;
	}

	public boolean isShadow() {
		return shadow;
	}

	public void setShadow(boolean shadow) {
		this.shadow = shadow;
	}

}
