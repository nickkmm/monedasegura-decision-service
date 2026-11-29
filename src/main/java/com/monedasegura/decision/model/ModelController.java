package com.monedasegura.decision.model;

import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ModelController {

	private final ModelRegistry registry;

	private final ModelActivationService activation;

	public ModelController(ModelRegistry registry, ModelActivationService activation) {
		this.registry = registry;
		this.activation = activation;
	}

	@GetMapping("/models")
	@PreAuthorize("hasAuthority('MODEL_READ')")
	public List<ModelVersionResponse> list() {
		return registry.list();
	}

	@PostMapping("/models/{modelId}/activate")
	@PreAuthorize("hasAuthority('MODEL_TRAIN')")
	public ModelVersionResponse activate(@PathVariable UUID modelId) {
		return activation.activate(modelId);
	}

}
