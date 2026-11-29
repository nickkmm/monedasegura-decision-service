package com.monedasegura.decision.rbac;

import com.monedasegura.decision.web.BusinessForbiddenException;
import com.monedasegura.decision.web.ConflictException;
import com.monedasegura.decision.web.NotFoundException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserAdminService {

	static final String EMAIL_TAKEN = "A user with this email already exists";

	private final AppUserRepository users;

	private final RoleRepository roles;

	private final UserRoleRepository userRoles;

	private final RolePermissionRepository rolePermissions;

	private final UserDirectory directory;

	private final PasswordEncoder passwordEncoder;

	public UserAdminService(AppUserRepository users, RoleRepository roles, UserRoleRepository userRoles,
			RolePermissionRepository rolePermissions, UserDirectory directory, PasswordEncoder passwordEncoder) {
		this.users = users;
		this.roles = roles;
		this.userRoles = userRoles;
		this.rolePermissions = rolePermissions;
		this.directory = directory;
		this.passwordEncoder = passwordEncoder;
	}

	@Transactional(readOnly = true)
	public List<UserResponse> list() {
		return users.findAllOutsideSystemDomain().stream().map(directory::describe).toList();
	}

	@Transactional(readOnly = true)
	public List<RoleResponse> roles() {
		return roles.findAll()
			.stream()
			.sorted(Comparator.comparing(role -> role.getCode().name()))
			.map(role -> new RoleResponse(role.getCode(), role.getName(),
					rolePermissions.findPermissionCodesByRoleCodes(List.of(role.getCode()))
						.stream()
						.distinct()
						.sorted(Comparator.comparing(Enum::name))
						.toList()))
			.toList();
	}

	@Transactional
	public UserResponse create(CreateUserRequest request) {
		String email = request.email().toLowerCase(Locale.ROOT);
		if (users.existsByEmailIgnoreCase(email)) {
			throw new ConflictException(EMAIL_TAKEN);
		}
		AppUser user = new AppUser();
		user.setFullName(request.fullName());
		user.setEmail(email);
		user.setPasswordHash(passwordEncoder.encode(request.password()));
		user.setActive(true);
		// Flushed here so a concurrent insert of the same email hits the unique index inside this try.
		try {
			users.saveAndFlush(user);
		}
		catch (DataIntegrityViolationException ex) {
			throw new ConflictException(EMAIL_TAKEN);
		}
		for (RoleCode code : new LinkedHashSet<>(request.roles())) {
			assign(user, code);
		}
		return directory.describe(user);
	}

	/** A caller can neither deactivate themself nor drop their own ADMIN role; nothing changes then. */
	@Transactional
	public UserResponse update(UUID userId, UpdateUserRequest request, UUID callerId) {
		AppUser user = users.findById(userId).orElseThrow(() -> new NotFoundException("User not found"));
		if (userId.equals(callerId)) {
			if (Boolean.FALSE.equals(request.active())) {
				throw new BusinessForbiddenException("You cannot deactivate your own user");
			}
			if (request.roles() != null && !request.roles().contains(RoleCode.ADMIN)
					&& userRoles.findRoleCodesByUserId(userId).contains(RoleCode.ADMIN)) {
				throw new BusinessForbiddenException("You cannot remove your own ADMIN role");
			}
		}
		if (request.roles() != null) {
			replaceRoles(user, Set.copyOf(request.roles()));
		}
		if (request.active() != null) {
			user.setActive(request.active());
		}
		return directory.describe(user);
	}

	// Kept roles keep their row, and so their original assigned_at.
	private void replaceRoles(AppUser user, Set<RoleCode> wanted) {
		Set<RoleCode> kept = new HashSet<>();
		List<UserRole> removed = new ArrayList<>();
		for (UserRole userRole : userRoles.findByUserId(user.getId())) {
			if (wanted.contains(userRole.getRole().getCode())) {
				kept.add(userRole.getRole().getCode());
			}
			else {
				removed.add(userRole);
			}
		}
		userRoles.deleteAll(removed);
		userRoles.flush();
		for (RoleCode code : wanted) {
			if (!kept.contains(code)) {
				assign(user, code);
			}
		}
	}

	private void assign(AppUser user, RoleCode code) {
		UserRole userRole = new UserRole();
		userRole.setUser(user);
		userRole.setRole(roles.findByCode(code).orElseThrow());
		userRoles.save(userRole);
	}

}
