package com.monedasegura.decision.feature;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * {@code features.recent-source}: where the recent-activity features are read from. {@code postgres} turns Redis
 * reads off (writes go on), for the latency comparison.
 */
@ConfigurationProperties("features")
public record FeatureStoreProperties(RecentSource recentSource) {

	public enum RecentSource {

		REDIS, POSTGRES

	}

}
