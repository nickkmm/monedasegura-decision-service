package com.monedasegura.decision.model;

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
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "model_version")
public class ModelVersion {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = true)
	@JoinColumn(name = "trained_by_id")
	private AppUser trainedBy;

	@Column(name = "version", length = 20, nullable = false)
	private String version;

	@Enumerated(EnumType.STRING)
	@Column(name = "trigger", length = 20, nullable = false)
	private ModelTrigger trigger;

	@Column(name = "algorithm", length = 30, nullable = false)
	private String algorithm;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "metrics_json", nullable = false)
	private Map<String, Object> metricsJson;

	@Column(name = "artifact_uri", length = 200, nullable = false)
	private String artifactUri;

	@JdbcTypeCode(SqlTypes.CHAR)
	@Column(name = "artifact_sha256", length = 64, nullable = false)
	private String artifactSha256;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", length = 20, nullable = false)
	private ModelStatus status;

	@Column(name = "trained_at", nullable = false)
	private Instant trainedAt;

	public UUID getId() {
		return id;
	}

	public AppUser getTrainedBy() {
		return trainedBy;
	}

	public void setTrainedBy(AppUser trainedBy) {
		this.trainedBy = trainedBy;
	}

	public String getVersion() {
		return version;
	}

	public void setVersion(String version) {
		this.version = version;
	}

	public ModelTrigger getTrigger() {
		return trigger;
	}

	public void setTrigger(ModelTrigger trigger) {
		this.trigger = trigger;
	}

	public String getAlgorithm() {
		return algorithm;
	}

	public void setAlgorithm(String algorithm) {
		this.algorithm = algorithm;
	}

	public Map<String, Object> getMetricsJson() {
		return metricsJson;
	}

	public void setMetricsJson(Map<String, Object> metricsJson) {
		this.metricsJson = metricsJson;
	}

	public String getArtifactUri() {
		return artifactUri;
	}

	public void setArtifactUri(String artifactUri) {
		this.artifactUri = artifactUri;
	}

	public String getArtifactSha256() {
		return artifactSha256;
	}

	public void setArtifactSha256(String artifactSha256) {
		this.artifactSha256 = artifactSha256;
	}

	public ModelStatus getStatus() {
		return status;
	}

	public void setStatus(ModelStatus status) {
		this.status = status;
	}

	public Instant getTrainedAt() {
		return trainedAt;
	}

	public void setTrainedAt(Instant trainedAt) {
		this.trainedAt = trainedAt;
	}

}
