package com.monedasegura.decision.feature;

import static org.assertj.core.api.Assertions.assertThat;

import com.monedasegura.decision.transaction.TransactionType;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class FeatureStoreKeysTests {

	private static final UUID ID = UUID.fromString("0b9f4a8e-3c55-4e0e-9d2b-8e1f0c6a7b21");

	@Test
	void keysAreThoseOfFeaturesMd() {
		assertThat(FeatureStoreKeys.transactions(ID)).isEqualTo("cust:" + ID + ":tx");
		assertThat(FeatureStoreKeys.last(ID)).isEqualTo("cust:" + ID + ":last");
		assertThat(FeatureStoreKeys.sessions(ID)).isEqualTo("cust:" + ID + ":auth");
		assertThat(FeatureStoreKeys.READY).isEqualTo("features:ready");
		assertThat(FeatureStoreKeys.REBUILDING).isEqualTo("features:rebuilding");
	}

	@Test
	void aTransactionMemberHoldsTheIdThePlainAmountAndTheCounterpartyHash() throws Exception {
		String hash = HexFormat.of()
			.formatHex(MessageDigest.getInstance("SHA-256").digest("acc-123 é".getBytes(StandardCharsets.UTF_8)))
			.substring(0, 12);

		assertThat(FeatureStoreKeys.transactionMember(ID, TransactionType.DEBIT, new BigDecimal("50000.00"),
				"  ACC-123 É "))
			.isEqualTo(ID + ":50000:" + hash);
		assertThat(FeatureStoreKeys.transactionMember(ID, TransactionType.TRANSFER, new BigDecimal("50000"), "acc-123 é"))
			.isEqualTo(ID + ":50000:" + hash);
		assertThat(FeatureStoreKeys.amount(new BigDecimal("0.00"))).isEqualTo("0");
		assertThat(FeatureStoreKeys.amount(new BigDecimal("1200000"))).isEqualTo("1200000");
	}

	@Test
	void anEmptyCounterpartyAndABalanceQueryUseADash() {
		assertThat(FeatureStoreKeys.transactionMember(ID, TransactionType.DEBIT, new BigDecimal("100"), null))
			.isEqualTo(ID + ":100:-");
		assertThat(FeatureStoreKeys.transactionMember(ID, TransactionType.DEBIT, new BigDecimal("100"), "   "))
			.isEqualTo(ID + ":100:-");
		assertThat(FeatureStoreKeys.transactionMember(ID, TransactionType.BALANCE_QUERY, new BigDecimal("7777"),
				"shop"))
			.isEqualTo(ID + ":0:-");
	}

	@Test
	void aSessionMemberHoldsTheIdAndTheType() {
		assertThat(FeatureStoreKeys.sessionMember(ID, "LOGIN_FAILED")).isEqualTo(ID + ":LOGIN_FAILED");
	}

	@Test
	void theScoreKeepsMicrosecondsInOrder() {
		Instant at = Instant.parse("2026-11-28T15:30:00.123456Z");

		assertThat(FeatureStoreKeys.score(at)).isEqualTo(Double.toString(at.toEpochMilli() + 0.456));
		assertThat(FeatureStoreKeys.scoreValue(at.plusNanos(1_000))).isGreaterThan(FeatureStoreKeys.scoreValue(at));
		assertThat(FeatureStoreKeys.epochMicros(at)).isEqualTo(at.toEpochMilli() * 1000 + 456);
	}

}
