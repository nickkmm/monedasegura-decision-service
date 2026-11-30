package com.monedasegura.decision.model;

import com.monedasegura.decision.model.ModelVersionResponse.Metrics;
import com.monedasegura.decision.model.ModelVersionResponse.QualityGate;
import com.monedasegura.decision.rbac.UserRef;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reads the model registry and maps a {@link ModelVersion} to the contract shape.
 */
@Service
public class ModelRegistry {

	private static final String QUALITY_GATE = "qualityGate";

	private final ModelVersionRepository models;

	private final JsonMapper jsonMapper;

	public ModelRegistry(ModelVersionRepository models, JsonMapper jsonMapper) {
		this.models = models;
		this.jsonMapper = jsonMapper;
	}

	/** Every version, newest first. */
	@Transactional(readOnly = true)
	public List<ModelVersionResponse> list() {
		return models.findAllByOrderByTrainedAtDesc().stream().map(this::describe).toList();
	}

	/** The {@code ACTIVE} version, if there is one. */
	@Transactional(readOnly = true)
	public Optional<ModelVersionResponse> active() {
		return models.findFirstByStatusOrderByTrainedAtDesc(ModelStatus.ACTIVE).map(this::describe);
	}

	/** The newest version by {@code trained_at}, whatever its status. */
	@Transactional(readOnly = true)
	public Optional<ModelVersionResponse> newest() {
		return models.findFirstByOrderByTrainedAtDesc().map(this::describe);
	}

	/** Needs an open transaction: {@code trainedBy} is lazy. */
	ModelVersionResponse describe(ModelVersion model) {
		Object qualityGate = model.getMetricsJson().get(QUALITY_GATE);
		return new ModelVersionResponse(model.getId(), model.getVersion(), model.getAlgorithm(), model.getTrigger(),
				model.getTrainedBy() == null ? null : UserRef.of(model.getTrainedBy()), model.getStatus(),
				jsonMapper.convertValue(model.getMetricsJson(), Metrics.class),
				qualityGate == null ? null : jsonMapper.convertValue(qualityGate, QualityGate.class),
				model.getTrainedAt());
	}

}
