package com.monedasegura.decision.scoring;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.monedasegura.decision.model.ModelTrigger;
import java.util.List;

/**
 * {@code RetrainRequest} of scoring-api.yaml. A null {@code validationFraction} or {@code randomSeed} is left out,
 * so the scoring-service uses its default.
 */
public record RetrainRequest(String version, ModelTrigger trigger, List<TrainingRow> rows,
		@JsonInclude(JsonInclude.Include.NON_NULL) Double validationFraction,
		@JsonInclude(JsonInclude.Include.NON_NULL) Integer randomSeed) {

}
