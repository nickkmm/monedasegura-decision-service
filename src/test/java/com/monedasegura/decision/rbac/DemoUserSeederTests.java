package com.monedasegura.decision.rbac;

import static org.assertj.core.api.Assertions.assertThat;

import com.monedasegura.decision.TestcontainersConfiguration;
import java.util.Collections;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

// Each test rolls back. The context has no demo password, so the startup run created nothing.
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class DemoUserSeederTests {

	private static final String DEMO_PASSWORD = "demo-password-for-tests";

	private static final Map<String, String> DEMO_ROLES = Map.of("valentina.rios@monedasegura.co", "ADMIN",
			"laura.mendez@monedasegura.co", "RISK_LEAD", "diego.salazar@monedasegura.co", "RISK_LEAD",
			"camilo.torres@monedasegura.co", "ANALYST", "laura.cardenas@monedasegura.co", "DATA_SCIENTIST",
			"mateo.rojas@monedasegura.co", "AUDITOR");

	@Autowired
	private AppUserRepository users;

	@Autowired
	private RoleRepository roles;

	@Autowired
	private UserRoleRepository userRoles;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void createsTheSixDemoUsersOnce() throws Exception {
		seeder(DEMO_PASSWORD).run(null);

		for (Map.Entry<String, String> demo : DEMO_ROLES.entrySet()) {
			AppUser user = users.findByEmail(demo.getKey()).orElseThrow();
			assertThat(user.isActive()).as(demo.getKey()).isTrue();
			assertThat(passwordEncoder.matches(DEMO_PASSWORD, user.getPasswordHash())).as(demo.getKey()).isTrue();
			assertThat(userRoles.findRoleCodesByUserId(user.getId())).as(demo.getKey())
				.containsExactly(RoleCode.valueOf(demo.getValue()));
		}

		seeder(DEMO_PASSWORD).run(null);

		assertThat(demoUserCount()).isEqualTo(6);
		assertThat(demoUserRoleCount()).isEqualTo(6);
	}

	@Test
	void createsNoUserWithoutAPassword() throws Exception {
		assertThat(demoUserCount()).isZero();

		seeder("   ").run(null);
		seeder(null).run(null);

		assertThat(demoUserCount()).isZero();
	}

	private DemoUserSeeder seeder(String password) {
		return new DemoUserSeeder(users, roles, userRoles, passwordEncoder, password);
	}

	private int demoUserCount() {
		return jdbc.queryForObject("SELECT count(*) FROM app_user WHERE email IN (" + placeholders() + ")",
				Integer.class, DEMO_ROLES.keySet().toArray());
	}

	private int demoUserRoleCount() {
		return jdbc.queryForObject("SELECT count(*) FROM user_role ur JOIN app_user u ON u.id = ur.user_id "
				+ "WHERE u.email IN (" + placeholders() + ")", Integer.class, DEMO_ROLES.keySet().toArray());
	}

	private static String placeholders() {
		return String.join(", ", Collections.nCopies(DEMO_ROLES.size(), "?"));
	}

}
