package com.monedasegura.decision.rule;

import com.monedasegura.decision.rbac.AppUser;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "rule_version")
public class RuleVersion {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "rule_id", nullable = false)
	private Rule rule;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "created_by_id", nullable = false)
	private AppUser createdBy;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "approved_by_id")
	private AppUser approvedBy;

	@Column(name = "version", nullable = false)
	private int version;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "condition_json", nullable = false)
	private Map<String, Object> conditionJson;

	@Enumerated(EnumType.STRING)
	@Column(name = "action", length = 10, nullable = false)
	private RuleAction action;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", length = 20, nullable = false)
	private RuleStatus status;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "backtest_json")
	private Map<String, Object> backtestJson;

	@CreationTimestamp
	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "approved_at")
	private Instant approvedAt;

	@Column(name = "rejection_reason", columnDefinition = "text")
	private String rejectionReason;

	public UUID getId() {
		return id;
	}

	public Rule getRule() {
		return rule;
	}

	public void setRule(Rule rule) {
		this.rule = rule;
	}

	public AppUser getCreatedBy() {
		return createdBy;
	}

	public void setCreatedBy(AppUser createdBy) {
		this.createdBy = createdBy;
	}

	public AppUser getApprovedBy() {
		return approvedBy;
	}

	public void setApprovedBy(AppUser approvedBy) {
		this.approvedBy = approvedBy;
	}

	public int getVersion() {
		return version;
	}

	public void setVersion(int version) {
		this.version = version;
	}

	public Map<String, Object> getConditionJson() {
		return conditionJson;
	}

	public void setConditionJson(Map<String, Object> conditionJson) {
		this.conditionJson = conditionJson;
	}

	public RuleAction getAction() {
		return action;
	}

	public void setAction(RuleAction action) {
		this.action = action;
	}

	public RuleStatus getStatus() {
		return status;
	}

	public void setStatus(RuleStatus status) {
		this.status = status;
	}

	public Map<String, Object> getBacktestJson() {
		return backtestJson;
	}

	public void setBacktestJson(Map<String, Object> backtestJson) {
		this.backtestJson = backtestJson;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getApprovedAt() {
		return approvedAt;
	}

	public void setApprovedAt(Instant approvedAt) {
		this.approvedAt = approvedAt;
	}

	public String getRejectionReason() {
		return rejectionReason;
	}

	public void setRejectionReason(String rejectionReason) {
		this.rejectionReason = rejectionReason;
	}

}
