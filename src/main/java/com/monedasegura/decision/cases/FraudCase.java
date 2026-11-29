package com.monedasegura.decision.cases;

import com.monedasegura.decision.decision.Decision;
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
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "fraud_case")
public class FraudCase {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "decision_id", nullable = false)
	private Decision decision;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "assigned_to_id")
	private AppUser assignedTo;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", length = 20, nullable = false)
	private CaseStatus status;

	@Enumerated(EnumType.STRING)
	@Column(name = "label", length = 20)
	private CaseLabel label;

	@Column(name = "notes", columnDefinition = "text")
	private String notes;

	@Column(name = "opened_at", nullable = false)
	private Instant openedAt;

	@Column(name = "resolved_at")
	private Instant resolvedAt;

	public UUID getId() {
		return id;
	}

	public Decision getDecision() {
		return decision;
	}

	public void setDecision(Decision decision) {
		this.decision = decision;
	}

	public AppUser getAssignedTo() {
		return assignedTo;
	}

	public void setAssignedTo(AppUser assignedTo) {
		this.assignedTo = assignedTo;
	}

	public CaseStatus getStatus() {
		return status;
	}

	public void setStatus(CaseStatus status) {
		this.status = status;
	}

	public CaseLabel getLabel() {
		return label;
	}

	public void setLabel(CaseLabel label) {
		this.label = label;
	}

	public String getNotes() {
		return notes;
	}

	public void setNotes(String notes) {
		this.notes = notes;
	}

	public Instant getOpenedAt() {
		return openedAt;
	}

	public void setOpenedAt(Instant openedAt) {
		this.openedAt = openedAt;
	}

	public Instant getResolvedAt() {
		return resolvedAt;
	}

	public void setResolvedAt(Instant resolvedAt) {
		this.resolvedAt = resolvedAt;
	}

}
