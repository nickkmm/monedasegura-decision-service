package com.monedasegura.decision.feature;

import com.monedasegura.decision.feature.FeatureStoreProperties.RecentSource;
import com.monedasegura.decision.feature.RedisRecentActivitySource.Decline;
import com.monedasegura.decision.feature.RedisRecentActivitySource.Lookup;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

/**
 * The source {@link FeatureService} uses. With {@code features.recent-source=redis} it reads Redis and falls back
 * to Postgres for the request whenever Redis declines it, fails or times out; with {@code postgres} it never
 * touches Redis.
 */
@Primary
@Component
public class RoutingRecentActivitySource implements RecentActivitySource {

	private static final Logger log = LoggerFactory.getLogger(RoutingRecentActivitySource.class);

	private final FeatureStoreProperties properties;

	private final RedisRecentActivitySource redis;

	private final PostgresRecentActivitySource postgres;

	private final FeatureStoreRebuilder rebuilder;

	public RoutingRecentActivitySource(FeatureStoreProperties properties, RedisRecentActivitySource redis,
			PostgresRecentActivitySource postgres, FeatureStoreRebuilder rebuilder) {
		this.properties = properties;
		this.redis = redis;
		this.postgres = postgres;
		this.rebuilder = rebuilder;
	}

	@Override
	public RecentActivity recentActivity(FeatureInput input) {
		if (properties.recentSource() == RecentSource.REDIS) {
			try {
				Lookup lookup = redis.lookup(input);
				if (lookup instanceof Lookup.Served served) {
					return served.activity();
				}
				// Out of order, stale or expired: the data is not wrong, Redis just cannot answer this request.
				if (((Lookup.Declined) lookup).reason() == Decline.MARKER_ABSENT) {
					rebuilder.trigger();
				}
			}
			catch (RuntimeException ex) {
				log.debug("Reading Redis failed, using Postgres: {}", ex.toString());
				rebuilder.trigger();
			}
		}
		return postgres.recentActivity(input);
	}

}
