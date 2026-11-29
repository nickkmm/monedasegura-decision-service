package com.monedasegura.decision.feature;

import java.util.Locale;

/**
 * The rules both recent-activity sources share, so Redis and Postgres give the same values.
 */
final class RecentActivityMath {

	static final double DEFAULT_MINUTES_SINCE_PREV = 10080.0;

	static final double MAX_SPEED_KMH = 2000.0;

	private RecentActivityMath() {
	}

	static double impliedSpeedKmh(double km, double minutes) {
		if (km == 0) {
			return 0.0;
		}
		if (minutes == 0) {
			return MAX_SPEED_KMH;
		}
		return Math.min(MAX_SPEED_KMH, km / (minutes / 60));
	}

	static String normalizedCounterparty(String counterparty) {
		return counterparty == null ? "" : counterparty.trim().toLowerCase(Locale.ROOT);
	}

}
