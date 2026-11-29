package com.monedasegura.decision.rule;

import static com.monedasegura.decision.rule.RuleFixtures.vector;
import static org.assertj.core.api.Assertions.assertThat;

import com.monedasegura.decision.TestcontainersConfiguration;
import com.monedasegura.decision.decision.Verdict;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class ActiveRuleCacheTests {

	@Autowired
	private ActiveRuleCache cache;

	@Autowired
	private RuleEvaluator evaluator;

	@Autowired
	private JdbcClient jdbc;

	@AfterEach
	void forgetRolledBackRules() {
		cache.invalidate();
	}

	@Test
	void loadsTheSeedRules() {
		cache.invalidate();

		assertThat(cache.rules()).extracting(ActiveRule::ruleCode)
			.containsExactlyInAnyOrder("SCORE_BLOCK", "SCORE_REVIEW", "VELOCITY_1H", "HIGH_AMOUNT_NEW_DEVICE",
					"ATO_FAILED_LOGINS");
		assertThat(cache.rules()).allSatisfy(rule -> {
			assertThat(rule.status()).isEqualTo(RuleStatus.ACTIVE);
			assertThat(rule.version()).isEqualTo(1);
		});
		assertThat(cache.rules()).filteredOn(rule -> rule.ruleCode().equals("VELOCITY_1H"))
			.singleElement()
			.satisfies(rule -> assertThat(rule.condition().all())
				.containsExactly(new Condition("tx_count_1h", ">", 5)));
	}

	@Test
	void reloadsAfterInvalidateAndSkipsOtherStatuses() {
		Map<String, Object> nightTravel = Map.of("category", "travel", "is_night", true);
		Evaluation before = evaluator.evaluate(vector(nightTravel), 0.1);
		assertThat(before.verdict()).isEqualTo(Verdict.APPROVE);

		UUID ruleId = insertRule("NIGHT_TRAVEL");
		UUID activeId = insertVersion(ruleId, 2, "ACTIVE");
		UUID draftId = insertVersion(ruleId, 3, "DRAFT");
		UUID shadowId = insertVersion(ruleId, 4, "SHADOW");
		UUID retiredId = insertVersion(ruleId, 1, "RETIRED");

		assertThat(evaluator.evaluate(vector(nightTravel), 0.1).hits()).hasSameSizeAs(before.hits());

		cache.invalidate();
		Evaluation after = evaluator.evaluate(vector(nightTravel), 0.1);

		assertThat(after.verdict()).isEqualTo(Verdict.BLOCK);
		assertThat(after.hits()).hasSize(before.hits().size() + 2);
		assertThat(after.hits()).extracting(RuleHitResult::ruleVersionId)
			.contains(activeId, shadowId)
			.doesNotContain(draftId, retiredId);
		assertThat(after.hits()).filteredOn(hit -> hit.ruleVersionId().equals(activeId))
			.singleElement()
			.isEqualTo(new RuleHitResult(activeId, ruleId, "NIGHT_TRAVEL", 2, RuleAction.BLOCK, true, false));
		assertThat(after.hits()).filteredOn(hit -> hit.ruleVersionId().equals(shadowId))
			.singleElement()
			.satisfies(hit -> assertThat(hit.shadow()).isTrue());

		assertThat(evaluator.evaluate(vector(Map.of("category", "home")), 0.1).verdict())
			.isEqualTo(Verdict.APPROVE);
	}

	private UUID insertRule(String code) {
		return jdbc.sql("INSERT INTO rule (code, name) VALUES (:code, :code) RETURNING id")
			.param("code", code)
			.query(UUID.class)
			.single();
	}

	private UUID insertVersion(UUID ruleId, int version, String status) {
		return jdbc.sql("""
				INSERT INTO rule_version (rule_id, created_by_id, version, condition_json, action, status)
				VALUES (:ruleId,
				        (SELECT id FROM app_user WHERE email = 'seed.author@monedasegura.local'),
				        :version,
				        '{"all":[{"feature":"category","op":"in","value":["travel"]},{"feature":"is_night","op":"=","value":true}]}'::jsonb,
				        'BLOCK',
				        :status)
				RETURNING id
				""")
			.param("ruleId", ruleId)
			.param("version", version)
			.param("status", status)
			.query(UUID.class)
			.single();
	}

}
