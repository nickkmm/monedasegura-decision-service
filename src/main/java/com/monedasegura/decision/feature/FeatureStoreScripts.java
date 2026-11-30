package com.monedasegura.decision.feature;

import java.util.List;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;

/**
 * The Lua scripts of the feature store. A script is one round trip on the shared connection, and Redis runs it
 * atomically.
 */
final class FeatureStoreScripts {

	/**
	 * KEYS[1] a sorted set; ARGV score, member, trim score, ttl seconds. Adds the fact, drops the facts older than
	 * the trim score and restarts the expiry.
	 */
	private static final String APPEND = """
			redis.call('ZADD', KEYS[1], ARGV[1], ARGV[2])
			redis.call('ZREMRANGEBYSCORE', KEYS[1], '-inf', '(' .. ARGV[3])
			redis.call('EXPIRE', KEYS[1], ARGV[4])
			""";

	/**
	 * The last KEYS is {@code cust:{id}:last}; the last three ARGV are lat, lon and at (epoch microseconds). Sets
	 * them only when the key is absent or the new {@code at} is later than the stored one.
	 */
	private static final String SET_LAST = """
			local at = redis.call('HGET', KEYS[#KEYS], 'at')
			if not at or tonumber(at) < tonumber(ARGV[#ARGV]) then
			  redis.call('HSET', KEYS[#KEYS], 'lat', ARGV[#ARGV - 2], 'lon', ARGV[#ARGV - 1], 'at', ARGV[#ARGV])
			end
			""";

	/** KEYS a sorted set; ARGV as {@link #APPEND}. */
	static final RedisScript<Long> APPEND_FACT = RedisScript.of(APPEND + "return 1", Long.class);

	/** KEYS {@code cust:{id}:last}; ARGV lat, lon, at. */
	static final RedisScript<Long> UPDATE_LAST = RedisScript.of(SET_LAST + "return 1", Long.class);

	/** KEYS {@code cust:{id}:tx}, {@code cust:{id}:last}; ARGV as {@link #APPEND}, then lat, lon, at. */
	static final RedisScript<Long> APPEND_TRANSACTION = RedisScript.of(APPEND + SET_LAST + "return 1", Long.class);

	/**
	 * KEYS {@code features:ready}, {@code cust:{id}:tx}, {@code cust:{id}:last}, {@code cust:{id}:auth}; ARGV the
	 * 24 h bound and the request's score. Everything one request needs: the marker, the facts in
	 * {@code [from, at)} with their scores, how many facts are at or after {@code at}, the last transaction and
	 * whether the tx key exists.
	 */
	@SuppressWarnings("rawtypes")
	static final RedisScript<List> READ = new DefaultRedisScript<>("""
			local ready = redis.call('GET', KEYS[1]) or ''
			local tx = redis.call('ZRANGEBYSCORE', KEYS[2], ARGV[1], '(' .. ARGV[2], 'WITHSCORES')
			local txLater = redis.call('ZCOUNT', KEYS[2], ARGV[2], '+inf')
			local last = redis.call('HGETALL', KEYS[3])
			local auth = redis.call('ZRANGEBYSCORE', KEYS[4], ARGV[1], '(' .. ARGV[2], 'WITHSCORES')
			local authLater = redis.call('ZCOUNT', KEYS[4], ARGV[2], '+inf')
			local txExists = redis.call('EXISTS', KEYS[2])
			return {ready, tx, txLater, last, auth, authLater, txExists}
			""", List.class);

	private FeatureStoreScripts() {
	}

}
