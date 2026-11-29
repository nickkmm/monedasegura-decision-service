package com.monedasegura.decision.feature;

import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Computes the feature vector of a transaction that is not stored yet. It reads only and writes nothing.
 */
@Service
public class FeatureService {

	private static final ZoneId COLOMBIA = ZoneId.of("America/Bogota");

	private static final Set<Integer> NIGHT_HOURS = Set.of(22, 23, 0, 1, 2, 3);

	private final RecentActivitySource recentActivity;

	private final ProfileFeatures profileFeatures;

	public FeatureService(RecentActivitySource recentActivity, ProfileFeatures profileFeatures) {
		this.recentActivity = recentActivity;
		this.profileFeatures = profileFeatures;
	}

	@Transactional(readOnly = true)
	public FeatureVector compute(FeatureInput input) {
		ProfileFeatures.Profile profile = profileFeatures.profile(input);
		RecentActivity recent = recentActivity.recentActivity(input);
		int hourOfDay = input.occurredAt().atZone(COLOMBIA).getHour();
		String category = input.category() == null || input.category().isBlank() ? FeatureCatalog.UNKNOWN_CATEGORY
				: input.category();

		Map<String, Object> values = new HashMap<>();
		values.put(FeatureCatalog.AMOUNT, input.amount().doubleValue());
		values.put(FeatureCatalog.AMOUNT_VS_AVG_30D, profile.amountVsAvg30d());
		values.put(FeatureCatalog.SPEND_24H, recent.spend24h());
		values.put(FeatureCatalog.TX_COUNT_5M, recent.txCount5m());
		values.put(FeatureCatalog.TX_COUNT_1H, recent.txCount1h());
		values.put(FeatureCatalog.SAME_AMOUNT_COUNTERPARTY_10M, recent.sameAmountCounterparty10m());
		values.put(FeatureCatalog.MINUTES_SINCE_PREV, recent.minutesSincePrev());
		values.put(FeatureCatalog.KM_FROM_HOME, profile.kmFromHome());
		values.put(FeatureCatalog.KM_FROM_PREV, recent.kmFromPrev());
		values.put(FeatureCatalog.IMPLIED_SPEED_KMH, recent.impliedSpeedKmh());
		values.put(FeatureCatalog.HOUR_OF_DAY, hourOfDay);
		values.put(FeatureCatalog.IS_NIGHT, NIGHT_HOURS.contains(hourOfDay));
		values.put(FeatureCatalog.CATEGORY, category);
		values.put(FeatureCatalog.IS_NEW_DEVICE, profile.isNewDevice());
		values.put(FeatureCatalog.DEVICE_AGE_DAYS, profile.deviceAgeDays());
		values.put(FeatureCatalog.CUSTOMERS_ON_DEVICE, profile.customersOnDevice());
		values.put(FeatureCatalog.FAILED_LOGINS_1H, recent.failedLogins1h());
		values.put(FeatureCatalog.PASSWORD_CHANGED_24H, recent.passwordChanged24h());
		values.put(FeatureCatalog.ACCOUNT_AGE_DAYS, profile.accountAgeDays());
		return FeatureVector.of(values);
	}

}
