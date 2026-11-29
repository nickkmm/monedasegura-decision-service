package com.monedasegura.decision;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class SchemaMigrationTests {

	private static final List<String> SEED_RULES = List.of("SCORE_BLOCK", "SCORE_REVIEW", "VELOCITY_1H",
			"HIGH_AMOUNT_NEW_DEVICE", "ATO_FAILED_LOGINS");

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void createsTheFifteenTables() {
		List<String> tables = jdbc.queryForList(
				"SELECT table_name FROM information_schema.tables WHERE table_schema = 'public'", String.class);

		assertThat(tables).contains("app_user", "role", "permission", "user_role", "role_permission", "customer",
				"device", "session_event", "transaction", "decision", "model_version", "rule", "rule_version",
				"decision_rule_hit", "fraud_case");
	}

	@Test
	void seedsTheRbacCatalog() {
		assertThat(jdbc.queryForObject("SELECT count(*) FROM permission", Integer.class)).isEqualTo(10);
		assertThat(jdbc.queryForObject("SELECT count(*) FROM role", Integer.class)).isEqualTo(5);

		Map<String, Integer> permissionsPerRole = jdbc
			.queryForList("SELECT r.code, count(rp.id) AS n FROM role r "
					+ "LEFT JOIN role_permission rp ON rp.role_id = r.id GROUP BY r.code")
			.stream()
			.collect(Collectors.toMap(row -> (String) row.get("code"), row -> ((Number) row.get("n")).intValue()));

		assertThat(permissionsPerRole).containsExactlyInAnyOrderEntriesOf(
				Map.of("ANALYST", 5, "RISK_LEAD", 7, "DATA_SCIENTIST", 5, "AUDITOR", 4, "ADMIN", 10));
	}

	@Test
	void seedsTheInitialRulesWithOneApprovedActiveVersion() {
		List<String> codes = jdbc.queryForList("SELECT code FROM rule", String.class);
		assertThat(codes).containsAll(SEED_RULES);

		for (String code : SEED_RULES) {
			List<Map<String, Object>> versions = jdbc.queryForList(
					"SELECT rv.status, rv.version, rv.approved_by_id <> rv.created_by_id AS two_step "
							+ "FROM rule_version rv JOIN rule r ON r.id = rv.rule_id WHERE r.code = ?",
					code);

			assertThat(versions).as(code).hasSize(1);
			assertThat(versions.get(0)).as(code)
				.containsEntry("status", "ACTIVE")
				.containsEntry("version", 1)
				.containsEntry("two_step", true);
		}
	}

	@Test
	void rejectsARuleVersionApprovedByItsAuthor() {
		assertThatThrownBy(() -> jdbc.update("""
				INSERT INTO rule_version (rule_id, created_by_id, approved_by_id, version, condition_json, action, status)
				SELECT r.id, u.id, u.id, 2, '{"all":[]}'::jsonb, 'BLOCK', 'ACTIVE'
				FROM rule r, app_user u
				WHERE r.code = 'SCORE_BLOCK' AND u.email = 'seed.author@monedasegura.local'
				""")).isInstanceOf(DataIntegrityViolationException.class);
	}

}
