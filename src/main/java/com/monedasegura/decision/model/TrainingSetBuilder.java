package com.monedasegura.decision.model;

import com.monedasegura.decision.cases.CaseLabel;
import com.monedasegura.decision.cases.FraudCaseRepository;
import com.monedasegura.decision.feature.FeatureInput;
import com.monedasegura.decision.feature.FeatureService;
import com.monedasegura.decision.feature.FeatureVector;
import com.monedasegura.decision.scoring.TrainingRow;
import com.monedasegura.decision.transaction.Scenario;
import com.monedasegura.decision.transaction.TransactionType;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Builds the rows sent to {@code POST /retrain}: every RESOLVED case labeled from its ORIGINAL decision's features,
 * plus the seed dataset with point-in-time features. The seed rows are computed once per instance and cached; the
 * case rows are read again on every build. Every row goes through {@link FeatureVector#of}, so only the catalog
 * features (never {@code scenario} or {@code source}) are sent.
 */
@Component
public class TrainingSetBuilder {

	private static final String SEED_PAGE = """
			SELECT id, customer_id, device_id, type, category, amount, latitude, longitude, counterparty, scenario,
			    occurred_at
			FROM transaction
			WHERE source = 'SEED_DATASET' AND type <> 'BALANCE_QUERY'
			ORDER BY occurred_at, id
			LIMIT :limit OFFSET :offset""";

	private final FraudCaseRepository cases;

	private final FeatureService featureService;

	private final JdbcClient jdbc;

	private final RetrainingProperties properties;

	private final Object seedLock = new Object();

	private List<TrainingRow> seedRows;

	public TrainingSetBuilder(FraudCaseRepository cases, FeatureService featureService, JdbcClient jdbc,
			RetrainingProperties properties) {
		this.cases = cases;
		this.featureService = featureService;
		this.jdbc = jdbc;
		this.properties = properties;
	}

	public List<TrainingRow> build() {
		List<TrainingRow> rows = new ArrayList<>();
		cases.findResolvedLabels()
			.forEach(resolved -> rows.add(new TrainingRow(FeatureVector.of(resolved.features()),
					resolved.label() == CaseLabel.CONFIRMED_FRAUD ? 1 : 0)));
		rows.addAll(seedRows());
		return rows;
	}

	/** For tests only: the next build computes the seed rows again. */
	void clearSeedCache() {
		synchronized (seedLock) {
			seedRows = null;
		}
	}

	private List<TrainingRow> seedRows() {
		synchronized (seedLock) {
			if (seedRows == null) {
				seedRows = computeSeedRows();
			}
			return seedRows;
		}
	}

	private List<TrainingRow> computeSeedRows() {
		int limit = properties.seedLimit() == null ? Integer.MAX_VALUE : properties.seedLimit();
		List<TrainingRow> rows = new ArrayList<>();
		while (rows.size() < limit) {
			int pageSize = Math.min(properties.seedBatchSize(), limit - rows.size());
			List<SeedTransaction> page = jdbc.sql(SEED_PAGE)
				.param("limit", pageSize)
				.param("offset", rows.size())
				.query(TrainingSetBuilder::seedTransaction)
				.list();
			for (SeedTransaction seed : page) {
				rows.add(new TrainingRow(featureService.compute(seed.input()), seed.label()));
			}
			if (page.size() < pageSize) {
				break;
			}
		}
		return List.copyOf(rows);
	}

	private static SeedTransaction seedTransaction(ResultSet rs, int rowNum) throws SQLException {
		UUID id = rs.getObject("id", UUID.class);
		FeatureInput input = new FeatureInput(rs.getObject("customer_id", UUID.class),
				rs.getObject("device_id", UUID.class), TransactionType.valueOf(rs.getString("type")),
				rs.getString("category"), rs.getBigDecimal("amount"), rs.getDouble("latitude"),
				rs.getDouble("longitude"), rs.getString("counterparty"), rs.getTimestamp("occurred_at").toInstant(),
				id);
		int label = Scenario.DATASET_FRAUD.name().equals(rs.getString("scenario")) ? 1 : 0;
		return new SeedTransaction(input, label);
	}

	private record SeedTransaction(FeatureInput input, int label) {

	}

}
