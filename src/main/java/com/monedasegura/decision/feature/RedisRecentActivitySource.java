package com.monedasegura.decision.feature;

import com.monedasegura.decision.customer.SessionEventType;
import com.monedasegura.decision.transaction.TransactionType;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.springframework.stereotype.Component;

/**
 * Computes the "recent facts" features from the facts in Redis, with the same windows and semantics as
 * {@link PostgresRecentActivitySource}, in one round trip. It declines a request it cannot answer exactly; a Redis
 * error or timeout is thrown.
 */
@Component
public class RedisRecentActivitySource implements RecentActivitySource {

	/** Older requests may need facts the 24 h trim already dropped. */
	static final Duration FRESHNESS = Duration.ofHours(1);

	private final FeatureStore store;

	public RedisRecentActivitySource(FeatureStore store) {
		this.store = store;
	}

	/** The values, when Redis has them; throws when it declines. */
	@Override
	public RecentActivity recentActivity(FeatureInput input) {
		if (lookup(input) instanceof Lookup.Served served) {
			return served.activity();
		}
		throw new IllegalStateException("Redis cannot give the exact recent activity of this request");
	}

	public Lookup lookup(FeatureInput input) {
		Instant at = input.occurredAt();
		if (at.isBefore(Instant.now().minus(FRESHNESS))) {
			return new Lookup.Declined(Decline.STALE);
		}
		List<?> reply = store.execute(redis -> redis.execute(FeatureStoreScripts.READ,
				List.of(FeatureStoreKeys.READY, FeatureStoreKeys.transactions(input.customerId()),
						FeatureStoreKeys.last(input.customerId()), FeatureStoreKeys.sessions(input.customerId())),
				FeatureStoreKeys.score(at.minus(FeatureStoreKeys.RETENTION)), FeatureStoreKeys.score(at)));
		Snapshot snapshot = Snapshot.of(reply);
		Decline decline = decline(input, snapshot, store.markerMustBeDeleted());
		if (decline != null) {
			return new Lookup.Declined(decline);
		}
		return new Lookup.Served(compute(input, snapshot));
	}

	/** The guards of a snapshot: null when Redis can answer exactly. */
	static Decline decline(FeatureInput input, Snapshot snapshot, boolean markerMustBeDeleted) {
		if (!"1".equals(snapshot.ready()) || markerMustBeDeleted) {
			return Decline.MARKER_ABSENT;
		}
		long atMicros = FeatureStoreKeys.epochMicros(input.occurredAt());
		Long lastAt = snapshot.lastAt();
		boolean lastIsLater = lastAt != null && lastAt >= atMicros;
		if (snapshot.transactionsLater() > 0 || snapshot.sessionsLater() > 0 || lastIsLater) {
			return Decline.OUT_OF_ORDER;
		}
		long fromMicros = FeatureStoreKeys.epochMicros(input.occurredAt().minus(FeatureStoreKeys.RETENTION));
		if (!snapshot.transactionsKeyExists() && lastAt != null && lastAt >= fromMicros) {
			return Decline.EXPIRED;
		}
		return null;
	}

	static RecentActivity compute(FeatureInput input, Snapshot snapshot) {
		Instant at = input.occurredAt();
		double from5m = FeatureStoreKeys.scoreValue(at.minus(Duration.ofMinutes(5)));
		double from10m = FeatureStoreKeys.scoreValue(at.minus(Duration.ofMinutes(10)));
		double from1h = FeatureStoreKeys.scoreValue(at.minus(Duration.ofHours(1)));
		String counterparty = RecentActivityMath.normalizedCounterparty(input.counterparty());
		boolean matchesCounterparty = !counterparty.isEmpty() && input.type() != TransactionType.BALANCE_QUERY;
		String cp = matchesCounterparty ? FeatureStoreKeys.counterpartyHash(counterparty) : null;

		int txCount5m = 0;
		int txCount1h = 0;
		int same10m = 0;
		BigDecimal spend = BigDecimal.ZERO;
		for (Scored fact : snapshot.transactions()) {
			String[] parts = fact.member().split(":");
			BigDecimal amount = new BigDecimal(parts[1]);
			spend = spend.add(amount);
			if (fact.score() >= from1h) {
				txCount1h++;
			}
			if (fact.score() >= from5m) {
				txCount5m++;
			}
			if (cp != null && fact.score() >= from10m && parts[2].equals(cp) && amount.compareTo(input.amount()) == 0) {
				same10m++;
			}
		}

		double minutesSincePrev = RecentActivityMath.DEFAULT_MINUTES_SINCE_PREV;
		double kmFromPrev = 0.0;
		if (snapshot.lastAt() != null) {
			Instant previous = Instant.EPOCH.plus(snapshot.lastAt(), ChronoUnit.MICROS);
			minutesSincePrev = Duration.between(previous, at).toNanos() / 60e9;
			kmFromPrev = Haversine.km(Double.parseDouble(snapshot.last().get("lat")),
					Double.parseDouble(snapshot.last().get("lon")), input.latitude(), input.longitude());
		}

		int failedLogins1h = 0;
		boolean passwordChanged24h = false;
		for (Scored fact : snapshot.sessions()) {
			String type = fact.member().substring(fact.member().lastIndexOf(':') + 1);
			if (type.equals(SessionEventType.LOGIN_FAILED.name()) && fact.score() >= from1h) {
				failedLogins1h++;
			}
			if (type.equals(SessionEventType.PASSWORD_CHANGED.name())) {
				passwordChanged24h = true;
			}
		}
		return new RecentActivity(txCount5m, txCount1h, same10m, spend.doubleValue(), minutesSincePrev, kmFromPrev,
				RecentActivityMath.impliedSpeedKmh(kmFromPrev, minutesSincePrev), failedLogins1h, passwordChanged24h);
	}

	/** What Redis answered for one request. */
	public sealed interface Lookup {

		record Served(RecentActivity activity) implements Lookup {

		}

		record Declined(Decline reason) implements Lookup {

		}

	}

	public enum Decline {

		/** {@code features:ready} is absent (or must be deleted): Redis may miss facts, a rebuild is due. */
		MARKER_ABSENT,
		/** A fact at or after the request's instant exists: the facts it needs may be trimmed or overwritten. */
		OUT_OF_ORDER,
		/** The request is older than {@link #FRESHNESS}. */
		STALE,
		/** The tx key expired, but a transaction in the last 24 h exists. */
		EXPIRED

	}

	/** A member and its score. */
	record Scored(String member, double score) {

	}

	/** The reply of {@link FeatureStoreScripts#READ}. */
	record Snapshot(String ready, List<Scored> transactions, long transactionsLater, Map<String, String> last,
			List<Scored> sessions, long sessionsLater, boolean transactionsKeyExists) {

		static Snapshot of(List<?> reply) {
			return new Snapshot((String) reply.get(0), scored((List<?>) reply.get(1)), (Long) reply.get(2),
					hash((List<?>) reply.get(3)), scored((List<?>) reply.get(4)), (Long) reply.get(5),
					(Long) reply.get(6) > 0);
		}

		Long lastAt() {
			String at = last.get("at");
			return at == null ? null : Long.valueOf(at);
		}

		private static List<Scored> scored(List<?> flat) {
			return IntStream.range(0, flat.size() / 2)
				.mapToObj(i -> new Scored((String) flat.get(2 * i), Double.parseDouble((String) flat.get(2 * i + 1))))
				.toList();
		}

		private static Map<String, String> hash(List<?> flat) {
			Map<String, String> hash = new HashMap<>();
			for (int i = 0; i + 1 < flat.size(); i += 2) {
				hash.put((String) flat.get(i), (String) flat.get(i + 1));
			}
			return hash;
		}

	}

}
