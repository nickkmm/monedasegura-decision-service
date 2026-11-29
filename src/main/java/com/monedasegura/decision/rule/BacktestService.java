package com.monedasegura.decision.rule;

import com.monedasegura.decision.web.ConflictException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Runs a {@code DRAFT} or {@code SHADOW} rule version against every resolved, labeled fraud case (model.md §6),
 * next to the rule's {@code ACTIVE} version, and stores the result in {@code rule_version.backtest_json}. A
 * {@code CONFIRMED_FRAUD} case is a positive and a {@code DISMISSED} one a negative.
 */
@Service
public class BacktestService {

	static final int PAGE_SIZE = 500;

	private static final String CASES = """
			SELECT c.id, c.label, d.score, d.features_json::text AS features
			FROM fraud_case c
			JOIN decision d ON d.id = c.decision_id
			WHERE c.status = 'RESOLVED' AND c.label IN ('CONFIRMED_FRAUD', 'DISMISSED')
			""";

	private static final TypeReference<Map<String, Object>> MAP = new TypeReference<>() {
	};

	private final RuleRepository rules;

	private final RuleVersionRepository versions;

	private final JdbcClient jdbc;

	private final JsonMapper jsonMapper;

	public BacktestService(RuleRepository rules, RuleVersionRepository versions, JdbcClient jdbc,
			JsonMapper jsonMapper) {
		this.rules = rules;
		this.versions = versions;
		this.jdbc = jdbc;
		this.jsonMapper = jsonMapper;
	}

	/** Holds the rule row lock for the whole run, so the stored result matches the condition it was computed for. */
	@Transactional
	public Backtest run(UUID ruleId, int number) {
		rules.findForUpdate(ruleId).orElseThrow(RuleService::ruleNotFound);
		RuleVersion version = versions.findWithUsersByRuleIdAndVersion(ruleId, number)
			.orElseThrow(RuleService::versionNotFound);
		if (version.getStatus() != RuleStatus.DRAFT && version.getStatus() != RuleStatus.SHADOW) {
			throw new ConflictException(
					"Only a DRAFT or SHADOW version can be backtested; this one is " + version.getStatus());
		}
		Instant runAt = Instant.now();
		Tally candidate = new Tally(ConditionSet.from(version.getConditionJson()));
		Tally active = versions.findByRuleIdAndStatus(ruleId, RuleStatus.ACTIVE)
			.stream()
			.findFirst()
			.map(activeVersion -> new Tally(ConditionSet.from(activeVersion.getConditionJson())))
			.orElse(null);
		long evaluated = 0;
		UUID after = null;
		List<LabeledCase> page;
		do {
			page = page(after);
			for (LabeledCase labeled : page) {
				candidate.add(labeled);
				if (active != null) {
					active.add(labeled);
				}
				after = labeled.id();
			}
			evaluated += page.size();
		}
		while (page.size() == PAGE_SIZE);
		Backtest backtest = new Backtest(runAt, evaluated, candidate.counts(),
				active == null ? null : active.counts());
		version.setBacktestJson(jsonMapper.convertValue(backtest, MAP));
		return backtest;
	}

	/** The next page of cases ordered by id, starting after {@code after} (from the first when null). */
	private List<LabeledCase> page(UUID after) {
		String sql = CASES + (after == null ? "" : "AND c.id > :after\n") + "ORDER BY c.id LIMIT :limit";
		JdbcClient.StatementSpec statement = jdbc.sql(sql).param("limit", PAGE_SIZE);
		if (after != null) {
			statement = statement.param("after", after);
		}
		return statement.query((rs, row) -> {
			BigDecimal score = rs.getBigDecimal("score");
			return new LabeledCase(rs.getObject("id", UUID.class), "CONFIRMED_FRAUD".equals(rs.getString("label")),
					jsonMapper.readValue(rs.getString("features"), MAP), score == null ? null : score.doubleValue());
		}).list();
	}

	private record LabeledCase(UUID id, boolean positive, Map<String, Object> features, Double score) {
	}

	private static final class Tally {

		private final ConditionSet conditions;

		private long truePositives;

		private long falsePositives;

		private long falseNegatives;

		private long trueNegatives;

		Tally(ConditionSet conditions) {
			this.conditions = conditions;
		}

		void add(LabeledCase labeled) {
			boolean flagged = RuleEvaluator.matches(conditions, labeled.features(), labeled.score());
			if (flagged && labeled.positive()) {
				truePositives++;
			}
			else if (flagged) {
				falsePositives++;
			}
			else if (labeled.positive()) {
				falseNegatives++;
			}
			else {
				trueNegatives++;
			}
		}

		BacktestCounts counts() {
			return new BacktestCounts(truePositives, falsePositives, falseNegatives, trueNegatives);
		}

	}

}
