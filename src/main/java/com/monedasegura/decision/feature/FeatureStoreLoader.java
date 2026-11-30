package com.monedasegura.decision.feature;

import com.monedasegura.decision.transaction.TransactionType;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.connection.ReturnType;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * Reloads the recent facts from Postgres into Redis, merging with the live writes (it never deletes a key), then
 * sets {@code features:ready} unless a live write failed meanwhile. Started by {@link FeatureStoreRebuilder}.
 */
@Component
class FeatureStoreLoader {

	private static final Logger log = LoggerFactory.getLogger(FeatureStoreLoader.class);

	/** The 24 h window plus the hour a request may be late (see {@link RedisRecentActivitySource#FRESHNESS}). */
	private static final Duration HORIZON = FeatureStoreKeys.RETENTION.plus(RedisRecentActivitySource.FRESHNESS);

	private static final Duration GUARD_TTL = Duration.ofSeconds(300);

	private static final int BATCH_SIZE = 500;

	private static final String TTL_SECONDS = Long.toString(FeatureStoreKeys.RETENTION.toSeconds());

	private final JdbcClient jdbc;

	private final FeatureStore store;

	private final OnlineStoreStatus status;

	private final AtomicInteger rebuilds = new AtomicInteger();

	FeatureStoreLoader(JdbcClient jdbc, FeatureStore store, OnlineStoreStatus status) {
		this.jdbc = jdbc;
		this.store = store;
		this.status = status;
	}

	@Async
	public void rebuildAsync() {
		try {
			rebuild();
		}
		catch (RuntimeException ex) {
			log.warn("The feature store rebuild failed", ex);
		}
		finally {
			status.rebuildFinished();
		}
	}

	/** How many rebuilds this instance ran, that is, took the {@code features:rebuilding} guard. */
	int rebuilds() {
		return rebuilds.get();
	}

	private void rebuild() {
		long failuresBefore = store.writeFailures();
		Boolean acquired;
		try {
			acquired = store
				.execute(redis -> redis.opsForValue().setIfAbsent(FeatureStoreKeys.REBUILDING, "1", GUARD_TTL));
		}
		catch (RuntimeException ex) {
			log.info("Redis is unreachable: the feature store is rebuilt on the next trigger ({})", ex.toString());
			return;
		}
		if (!Boolean.TRUE.equals(acquired)) {
			log.info("{} exists: another instance rebuilds the feature store", FeatureStoreKeys.REBUILDING);
			return;
		}
		try {
			rebuilds.incrementAndGet();
			Instant from = Instant.now().minus(HORIZON);
			loadTransactions(from);
			loadSessionEvents(from);
			loadLastTransactions();
			if (store.writeFailures() != failuresBefore) {
				log.warn("A Redis write failed during the rebuild: {} stays absent", FeatureStoreKeys.READY);
				return;
			}
			store.execute(redis -> {
				redis.opsForValue().set(FeatureStoreKeys.READY, "1");
				return null;
			});
			log.info("The feature store is rebuilt");
		}
		finally {
			store.execute(redis -> redis.delete(FeatureStoreKeys.REBUILDING));
		}
	}

	private void loadTransactions(Instant from) {
		Batch batch = new Batch();
		jdbc.sql("""
				SELECT id, customer_id, type, amount, counterparty, occurred_at
				FROM transaction
				WHERE occurred_at >= :from
				ORDER BY occurred_at
				""").param("from", FeatureSql.utc(from)).query(rs -> {
			Instant occurredAt = rs.getObject("occurred_at", OffsetDateTime.class).toInstant();
			String member = FeatureStoreKeys.transactionMember(rs.getObject("id", UUID.class),
					TransactionType.valueOf(rs.getString("type")), rs.getBigDecimal("amount"),
					rs.getString("counterparty"));
			batch.add(FeatureStoreScripts.APPEND_FACT,
					List.of(FeatureStoreKeys.transactions(rs.getObject("customer_id", UUID.class))),
					List.of(FeatureStoreKeys.score(occurredAt), member, FeatureStoreWriter.trimScore(occurredAt),
							TTL_SECONDS));
		});
		batch.flush();
	}

	private void loadSessionEvents(Instant from) {
		Batch batch = new Batch();
		jdbc.sql("""
				SELECT id, customer_id, event_type, occurred_at
				FROM session_event
				WHERE occurred_at >= :from
				ORDER BY occurred_at
				""").param("from", FeatureSql.utc(from)).query(rs -> {
			Instant occurredAt = rs.getObject("occurred_at", OffsetDateTime.class).toInstant();
			String member = FeatureStoreKeys.sessionMember(rs.getObject("id", UUID.class), rs.getString("event_type"));
			batch.add(FeatureStoreScripts.APPEND_FACT,
					List.of(FeatureStoreKeys.sessions(rs.getObject("customer_id", UUID.class))),
					List.of(FeatureStoreKeys.score(occurredAt), member, FeatureStoreWriter.trimScore(occurredAt),
							TTL_SECONDS));
		});
		batch.flush();
	}

	private void loadLastTransactions() {
		Batch batch = new Batch();
		jdbc.sql("""
				SELECT DISTINCT ON (customer_id) customer_id, latitude, longitude, occurred_at
				FROM transaction
				ORDER BY customer_id, occurred_at DESC
				""").query(rs -> {
			Instant occurredAt = rs.getObject("occurred_at", OffsetDateTime.class).toInstant();
			batch.add(FeatureStoreScripts.UPDATE_LAST,
					List.of(FeatureStoreKeys.last(rs.getObject("customer_id", UUID.class))),
					List.of(Double.toString(rs.getDouble("latitude")), Double.toString(rs.getDouble("longitude")),
							Long.toString(FeatureStoreKeys.epochMicros(occurredAt))));
		});
		batch.flush();
	}

	/** Script calls sent to Redis in one pipeline per {@link #BATCH_SIZE}. */
	private final class Batch {

		private final List<Call> calls = new ArrayList<>();

		void add(RedisScript<Long> script, List<String> keys, List<String> args) {
			byte[][] keysAndArgs = Stream.concat(keys.stream(), args.stream())
				.map(value -> value.getBytes(StandardCharsets.UTF_8))
				.toArray(byte[][]::new);
			calls.add(new Call(script.getScriptAsString().getBytes(StandardCharsets.UTF_8), keys.size(), keysAndArgs));
			if (calls.size() == BATCH_SIZE) {
				flush();
			}
		}

		void flush() {
			if (calls.isEmpty()) {
				return;
			}
			store.execute(redis -> redis.executePipelined((RedisCallback<Object>) connection -> {
				for (Call call : calls) {
					connection.scriptingCommands().eval(call.script(), ReturnType.INTEGER, call.keyCount(),
							call.keysAndArgs());
				}
				return null;
			}));
			calls.clear();
		}

	}

	private record Call(byte[] script, int keyCount, byte[][] keysAndArgs) {

	}

}
