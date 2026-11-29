package com.monedasegura.decision.model;

import static org.assertj.core.api.Assertions.assertThat;

import com.monedasegura.decision.TestcontainersConfiguration;
import com.monedasegura.decision.cases.FraudCaseRepository;
import com.monedasegura.decision.feature.FeatureCatalog;
import com.monedasegura.decision.feature.FeatureInput;
import com.monedasegura.decision.feature.FeatureService;
import com.monedasegura.decision.feature.FeatureVector;
import com.monedasegura.decision.model.RetrainingFixtures.Transaction;
import com.monedasegura.decision.scoring.TrainingRow;
import com.monedasegura.decision.transaction.TransactionType;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class TrainingSetBuilderTests {

	private static final Instant T = Instant.parse("2026-10-01T15:00:00Z");

	@Autowired
	private TrainingSetBuilder builder;

	@Autowired
	private FeatureService featureService;

	@Autowired
	private FraudCaseRepository cases;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private JsonMapper json;

	private RetrainingFixtures fixtures;

	@BeforeEach
	void clean() {
		fixtures = new RetrainingFixtures(jdbc, json);
		fixtures.clean();
		builder.clearSeedCache();
	}

	@Test
	void labelsResolvedCasesFromTheOriginalDecisionAndSeedRowsFromPointInTimeFeatures() {
		Transaction confirmed = fixtures.decidedTransaction(1);
		fixtures.fraudCase(confirmed.decisionId(), "RESOLVED", "CONFIRMED_FRAUD", T);
		// The case points at the re-evaluation: the label still goes with the ORIGINAL decision's features.
		Transaction dismissed = fixtures.decidedTransaction(2);
		UUID reevaluation = fixtures.decision(dismissed.id(), "REEVALUATION", 3);
		fixtures.fraudCase(reevaluation, "RESOLVED", "DISMISSED", T);
		fixtures.fraudCase(fixtures.decidedTransaction(4).decisionId(), "OPEN", null, null);
		fixtures.fraudCase(fixtures.decidedTransaction(5).decisionId(), "IN_REVIEW", null, null);
		UUID customer = fixtures.customer();
		UUID fraud = fixtures.seedTransaction(customer, "DEBIT", "DATASET_FRAUD", 90_000, T);
		Instant later = T.plus(Duration.ofMinutes(10));
		UUID normal = fixtures.seedTransaction(customer, "DEBIT", "NORMAL", 20_000, later);
		fixtures.seedTransaction(customer, "BALANCE_QUERY", "NORMAL", 0, T.plus(Duration.ofMinutes(20)));

		List<TrainingRow> rows = builder.build();

		assertThat(rows).hasSize(4);
		assertThat(rows).allSatisfy(row -> {
			assertThat(row.features().asMap().keySet()).containsExactlyElementsOf(FeatureCatalog.vectorNames());
			assertThat(row.features().asMap()).doesNotContainKeys("scenario", "source");
		});
		assertThat(rows).contains(new TrainingRow(FeatureVector.of(fixtures.featuresJson(confirmed.decisionId())), 1),
				new TrainingRow(FeatureVector.of(fixtures.featuresJson(dismissed.decisionId())), 0));
		assertThat(rows).noneMatch(row -> row.features().asMap().equals(RetrainingFixtures.features(3)));
		assertThat(rows).noneMatch(row -> row.features().asMap().equals(RetrainingFixtures.features(4)));
		assertThat(rows).noneMatch(row -> row.features().asMap().equals(RetrainingFixtures.features(5)));

		FeatureVector fraudFeatures = featureService.compute(seedInput(customer, fraud, 90_000, T));
		FeatureVector normalFeatures = featureService.compute(seedInput(customer, normal, 20_000, later));
		assertThat(rows).contains(new TrainingRow(fraudFeatures, 1), new TrainingRow(normalFeatures, 0));
		assertThat(fraudFeatures.get("tx_count_1h")).isEqualTo(0);
		assertThat(normalFeatures.get("tx_count_1h")).isEqualTo(1);
	}

	@Test
	void stopsAtTheSeedLimit() {
		UUID customer = fixtures.customer();
		for (int i = 0; i < 3; i++) {
			fixtures.seedTransaction(customer, "DEBIT", "NORMAL", 1000, T.plus(Duration.ofMinutes(i)));
		}
		TrainingSetBuilder limited = new TrainingSetBuilder(cases, featureService, jdbc,
				new RetrainingProperties(2, 50, 1));

		assertThat(limited.build()).hasSize(2);
	}

	@Test
	void reusesTheSeedRowsButReadsTheCasesAgain() {
		UUID customer = fixtures.customer();
		for (int i = 0; i < 3; i++) {
			fixtures.seedTransaction(customer, "DEBIT", "NORMAL", 1000, T.plus(Duration.ofMinutes(i)));
		}
		TrainingSetBuilder unlimited = new TrainingSetBuilder(cases, featureService, jdbc,
				new RetrainingProperties(null, 50, 2));
		assertThat(unlimited.build()).hasSize(3);

		fixtures.seedTransaction(customer, "DEBIT", "DATASET_FRAUD", 1000, T.plus(Duration.ofMinutes(5)));
		fixtures.resolvedCase("CONFIRMED_FRAUD", T);
		List<TrainingRow> second = unlimited.build();

		assertThat(second).hasSize(4);
		assertThat(second).filteredOn(row -> row.features().asMap().equals(RetrainingFixtures.features(1)))
			.singleElement()
			.extracting(TrainingRow::label)
			.isEqualTo(1);
		assertThat(second).filteredOn(row -> row.label() == 1).hasSize(1);

		unlimited.clearSeedCache();
		assertThat(unlimited.build()).hasSize(5);
	}

	private static FeatureInput seedInput(UUID customer, UUID transactionId, long amount, Instant occurredAt) {
		return new FeatureInput(customer, null, TransactionType.DEBIT, "shopping_net", BigDecimal.valueOf(amount),
				3.4516, -76.5320, null, occurredAt, transactionId);
	}

}
