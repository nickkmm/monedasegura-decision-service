package com.monedasegura.decision.feature;

/**
 * Computes the "recent facts" features of a transaction that is not stored yet.
 */
public interface RecentActivitySource {

	RecentActivity recentActivity(FeatureInput input);

}
