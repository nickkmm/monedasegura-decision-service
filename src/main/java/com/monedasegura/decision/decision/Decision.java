package com.monedasegura.decision.decision;

import com.monedasegura.decision.model.ModelVersion;
import com.monedasegura.decision.transaction.Transaction;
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
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "decision")
public class Decision {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "transaction_id", nullable = false)
	private Transaction transaction;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "model_version_id")
	private ModelVersion modelVersion;

	@Enumerated(EnumType.STRING)
	@Column(name = "kind", length = 20, nullable = false)
	private DecisionKind kind;

	@Enumerated(EnumType.STRING)
	@Column(name = "verdict", length = 10, nullable = false)
	private Verdict verdict;

	@Column(name = "score", precision = 5, scale = 4)
	private BigDecimal score;

	@Column(name = "degraded", nullable = false)
	private boolean degraded;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "features_json", nullable = false)
	private Map<String, Object> featuresJson;

	@Column(name = "latency_ms", nullable = false)
	private int latencyMs;

	@Column(name = "decided_at", nullable = false)
	private Instant decidedAt;

	public UUID getId() {
		return id;
	}

	public Transaction getTransaction() {
		return transaction;
	}

	public void setTransaction(Transaction transaction) {
		this.transaction = transaction;
	}

	public ModelVersion getModelVersion() {
		return modelVersion;
	}

	public void setModelVersion(ModelVersion modelVersion) {
		this.modelVersion = modelVersion;
	}

	public DecisionKind getKind() {
		return kind;
	}

	public void setKind(DecisionKind kind) {
		this.kind = kind;
	}

	public Verdict getVerdict() {
		return verdict;
	}

	public void setVerdict(Verdict verdict) {
		this.verdict = verdict;
	}

	public BigDecimal getScore() {
		return score;
	}

	public void setScore(BigDecimal score) {
		this.score = score;
	}

	public boolean isDegraded() {
		return degraded;
	}

	public void setDegraded(boolean degraded) {
		this.degraded = degraded;
	}

	public Map<String, Object> getFeaturesJson() {
		return featuresJson;
	}

	public void setFeaturesJson(Map<String, Object> featuresJson) {
		this.featuresJson = featuresJson;
	}

	public int getLatencyMs() {
		return latencyMs;
	}

	public void setLatencyMs(int latencyMs) {
		this.latencyMs = latencyMs;
	}

	public Instant getDecidedAt() {
		return decidedAt;
	}

	public void setDecidedAt(Instant decidedAt) {
		this.decidedAt = decidedAt;
	}

}
