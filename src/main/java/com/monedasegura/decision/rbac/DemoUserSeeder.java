package com.monedasegura.decision.rbac;

import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Creates the six demo users when {@code DEMO_USERS_PASSWORD} is set; existing emails are left as they are. */
@Component
public class DemoUserSeeder implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(DemoUserSeeder.class);

	static final List<DemoUser> DEMO_USERS = List.of(
			new DemoUser("Valentina Ríos", RoleCode.ADMIN, "valentina.rios@monedasegura.co"),
			new DemoUser("Laura Méndez", RoleCode.RISK_LEAD, "laura.mendez@monedasegura.co"),
			new DemoUser("Diego Salazar", RoleCode.RISK_LEAD, "diego.salazar@monedasegura.co"),
			new DemoUser("Camilo Torres", RoleCode.ANALYST, "camilo.torres@monedasegura.co"),
			new DemoUser("Laura Cárdenas", RoleCode.DATA_SCIENTIST, "laura.cardenas@monedasegura.co"),
			new DemoUser("Mateo Rojas", RoleCode.AUDITOR, "mateo.rojas@monedasegura.co"));

	private final AppUserRepository users;

	private final RoleRepository roles;

	private final UserRoleRepository userRoles;

	private final PasswordEncoder passwordEncoder;

	private final String password;

	public DemoUserSeeder(AppUserRepository users, RoleRepository roles, UserRoleRepository userRoles,
			PasswordEncoder passwordEncoder, @Value("${demo.users-password:}") String password) {
		this.users = users;
		this.roles = roles;
		this.userRoles = userRoles;
		this.passwordEncoder = passwordEncoder;
		this.password = password;
	}

	@Override
	@Transactional
	public void run(ApplicationArguments args) {
		if (password == null || password.isBlank()) {
			return;
		}
		int created = 0;
		for (DemoUser demo : DEMO_USERS) {
			String email = demo.email().toLowerCase(Locale.ROOT);
			if (users.findByEmail(email).isPresent()) {
				continue;
			}
			AppUser user = new AppUser();
			user.setFullName(demo.fullName());
			user.setEmail(email);
			user.setPasswordHash(passwordEncoder.encode(password));
			user.setActive(true);
			users.save(user);

			UserRole userRole = new UserRole();
			userRole.setUser(user);
			userRole.setRole(roles.findByCode(demo.role()).orElseThrow());
			userRoles.save(userRole);
			created++;
		}
		log.info("Demo users: created {}", created);
	}

	record DemoUser(String fullName, RoleCode role, String email) {
	}

}
