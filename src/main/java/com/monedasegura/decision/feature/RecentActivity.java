package com.monedasegura.decision.feature;

/**
 * The nine "recent facts" features of docs/features.md.
 */
public record RecentActivity(
		int txCount5m,
		int txCount1h,
		int sameAmountCounterparty10m,
		double spend24h,
		double minutesSincePrev,
		double kmFromPrev,
		double impliedSpeedKmh,
		int failedLogins1h,
		boolean passwordChanged24h) {

}
