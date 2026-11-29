package com.monedasegura.decision.model;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Retraining settings. A null {@code seedLimit} sends every seed transaction; {@code seedBatchSize} is how many seed
 * transactions are read per query.
 */
@ConfigurationProperties("retraining")
public record RetrainingProperties(Integer seedLimit, @DefaultValue("50") int minNewLabels,
		@DefaultValue("1000") int seedBatchSize) {

}
