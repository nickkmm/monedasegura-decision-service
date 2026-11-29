# User and role administration endpoints

> Issue #10: Add user and role administration endpoints

## Summary
- Adds the four `users`-tag operations of `decision-api.yaml` (`GET /users`, `POST /users`, `PATCH /users/{userId}`, `GET /roles`) to the `rbac` package. All four are guarded by `hasAuthority('USER_ADMIN')`.
- Reuses `UserDirectory.describe` for the `User` shape and the `web` exceptions for errors. Responses are DTOs only, so the password hash is never serialized.
- Emails are trimmed and lowercased before they are checked and stored. Uniqueness is checked case-insensitively, and a race on the unique index still returns 409.
- An admin can't lock themself out: deactivating themself or dropping their own ADMIN role returns 403.
- No migration: `V1`/`V2` already hold every table and the seeded role catalog.

## Context
- **Contract**: `<main checkout>/../monedasegura-infra/docs/api/decision-api.yaml`, lines ~651-740 (`/users`, `/users/{userId}`, `/roles`), plus the schemas `User`, `Role`, `RoleCode` and `PermissionCode`. `GET /users` and `GET /roles` return **plain JSON arrays**, not pages. The RBAC catalog is in `model.md` §4.
- **Schema** (`src/main/resources/db/migration/V1__schema.sql`):
  - `app_user` has `email varchar(160) UNIQUE`, which is exact-case. `full_name` is `varchar(120)` and `password_hash` is `varchar(100)`.
  - `user_role` has `UNIQUE (user_id, role_id)` and `assigned_at DEFAULT now()`.
- **Seed data** (`V2__seed_rbac_and_rules.sql`):
  - 10 permissions and 5 roles. ADMIN holds all 10 permissions.
  - Two inactive system users, `seed.author@monedasegura.local` and `seed.approver@monedasegura.local`, with password hash `'!'`.
- **Existing rbac code** (`src/main/java/com/monedasegura/decision/rbac/`):
  - Entities and repositories: `AppUser` and `AppUserRepository` (`findByEmail`), `Role` and `RoleRepository` (`findByCode`), `UserRole` (with `@CreationTimestamp assignedAt`), `UserRoleRepository` (`findRoleCodesByUserId`), and `RolePermissionRepository` (`findPermissionCodesByRoleCodes`). The enums are `RoleCode` and `PermissionCode`.
  - `UserDirectory.describe(AppUser)` builds `UserResponse`, the contract's `User`, with roles and de-duplicated permissions sorted by code. Login and `/me` already use it.
  - `AuthService.login` lowercases the email and rejects inactive users with 401.
  - `AuthController` maps `/auth/login` and `/me` with no `/api/v1` prefix, because the context path adds it.
  - `CurrentUser.id()` returns the caller's id.
  - `DemoUserSeeder` and `TestAuth` show how a user and its `user_role` rows are created with the BCrypt `PasswordEncoder` bean.
- **Errors** (`src/main/java/com/monedasegura/decision/web/`):
  - `ApiExceptionHandler` maps `NotFoundException` to 404, `ConflictException` to 409 and `BusinessForbiddenException` to 403.
  - `@PreAuthorize` denials (`AccessDeniedException`) become 403.
  - Bean-validation failures become 400 with an `errors` array of `{field, message}`. Unreadable JSON, which includes an unknown enum value, becomes 400 with an `errors` entry for `body`.
  - All of these are problem+json.
- **Security**: `security/SecurityConfiguration` has `@EnableMethodSecurity` and reads authorities from the JWT `permissions` claim with no prefix.
- **Tests**: `src/test/java/com/monedasegura/decision/rbac/MeControllerTests.java` and `AuthControllerTests.java` show the pattern to follow: `@SpringBootTest`, `@AutoConfigureMockMvc`, `@Import({TestcontainersConfiguration.class, TestAuth.class})`, the Jackson 3 `JsonMapper`, and `AuthControllerTests.assertNoSecrets`.

## Requirements
1. Add a `UserAdminController` in `com.monedasegura.decision.rbac` that maps `GET /users`, `POST /users`, `PATCH /users/{userId}` and `GET /roles`. Annotate each handler with `@PreAuthorize("hasAuthority('USER_ADMIN')")`. Never check roles. Put the business logic in a `@Service` in the same package, for example `UserAdminService`.
2. Use request records with bean validation:
   - **Create:**
     - `fullName`: `@NotBlank`, at most 120 characters.
     - `email`: `@NotBlank`, `@Email`, at most 160 characters. Trim it in the compact constructor, as `LoginRequest` does.
     - `password`: `@NotBlank`, at least 10 characters. Its UTF-8 encoding must be at most 72 bytes (BCrypt's limit), and a longer one gets a 400 with an `errors` entry whose field is `password`, never a 500.
     - `roles`: `@NotNull`, at least one item, elements `@NotNull RoleCode`.
   - **Update:**
     - `roles`: optional, and when present at least one item with non-null elements.
     - `active`: optional `Boolean`.
     - A body where both are null or absent is a 400 with a non-empty `errors` array.
3. `POST /users`:
   - Lowercase the trimmed email with `Locale.ROOT`.
   - Reject an email in the reserved `@monedasegura.local` domain with 400 and an `errors` entry for `email`.
   - Return 409 (`ConflictException`) when any user already has that email, compared case-insensitively.
   - Hash the password with the existing `PasswordEncoder` bean and save the user with `active = true`.
   - Save one `user_role` per distinct role, and let `assigned_at` come from `@CreationTimestamp`.
   - Return **201** with the `User` from `UserDirectory.describe`.
   - If a concurrent insert violates the unique index, translate the `DataIntegrityViolationException` to 409, never a 500.
4. `PATCH /users/{userId}`:
   - Return 404 (`NotFoundException`) for an unknown id. A malformed UUID returns 400.
   - When the target is the caller (`CurrentUser.id()`), throw `BusinessForbiddenException` (403) if `active == false`, or if `roles` is present and doesn't contain `ADMIN` while the caller currently has ADMIN. Nothing is changed in that case.
   - When `roles` is present, replace the user's role set with exactly that distinct set. Delete the rows that are no longer wanted and insert the missing ones, and flush the deletes before the inserts. Rows for roles that are kept keep their original `assigned_at`.
   - When `active` is present, set it.
   - Users are never deleted. Return 200 with the described `User`.
5. `GET /users`:
   - Return a JSON array of `User` for every user whose email does not end with `@monedasegura.local`.
   - Order it by `fullName`, then by `email` as a tie-break.
   - Build each element with `UserDirectory.describe`.
6. `GET /roles`:
   - Return a JSON array of `{code, name, permissions}` for all roles in the database, ordered by `code`.
   - `permissions` holds that role's permission codes, sorted and distinct, read from `role_permission`. Add a repository query if one is needed.
7. No response from these endpoints serializes `AppUser`, `Role` or any other entity. Only records or DTOs such as `UserResponse` and a new `RoleResponse` are returned. No response contains `passwordHash`, `password_hash` or the BCrypt hash.
8. Add `src/test/java/com/monedasegura/decision/rbac/UserAdminControllerTests.java`, an integration test against Testcontainers Postgres that uses `TestAuth`. It covers every acceptance criterion below.
9. No new Flyway migration, and no edits to `V1` or `V2`.

## Acceptance criteria
Each criterion is covered by a test in `UserAdminControllerTests`, which `./mvnw -B verify` runs.

1. An ADMIN (`auth.createUser(RoleCode.ADMIN)`) creates a user with `POST /users`:
   - It returns 201. The body has the `id`, the lowercased `email`, `active: true`, the `roles`, and the sorted permissions of those roles. For RISK_LEAD those are `CASE_READ, CASE_RESOLVE, DASHBOARD_READ, MODEL_READ, RULE_APPROVE, RULE_READ, RULE_WRITE`.
   - `POST /auth/login` with that email and password then returns 200.
   - `GET /users` contains the new user with the same permissions.
   - `assertNoSecrets` passes on the create and list responses.
2. `POST /users` with an email that differs only in letter case from an existing user's email returns 409 problem+json.
3. `POST /users` with a 9-character password returns 400 problem+json, and its `errors` array has an entry with `field = "password"`.
4. `POST /users` with an unknown role code, with `roles: []`, or with an email in the `@monedasegura.local` domain returns 400 problem+json with a non-empty `errors` array.
5. `PATCH /users/{random UUID}` with `{"active": false}` returns 404 problem+json. `PATCH` with `{}` returns 400 problem+json.
6. `PATCH /users/{id}` with `{"active": false}` returns 200 with `active: false`. After that, `POST /auth/login` for that user returns 401.
7. `PATCH /users/{id}` with `{"roles": ["AUDITOR"]}` returns 200. After that, a fresh login of that user followed by `GET /me` shows `roles: ["AUDITOR"]` and the permissions `CASE_READ, DASHBOARD_READ, MODEL_READ, RULE_READ`.
8. An ANALYST token gets 403 problem+json on each of `GET /users`, `POST /users`, `PATCH /users/{id}` and `GET /roles`, and the user targeted by the PATCH is unchanged. A request with no token gets 401 on at least one of these endpoints.
9. An ADMIN sending `PATCH /users/{ownId}` with `{"active": false}` gets 403 problem+json, and the same with `{"roles": ["ANALYST"]}` gets 403. The admin's row stays active and keeps ADMIN, which is checked through `GET /me` or the database.
10. `GET /users` contains no email ending in `@monedasegura.local` and is sorted by `fullName`.
11. `GET /roles` returns exactly 5 roles (`ADMIN, ANALYST, AUDITOR, DATA_SCIENTIST, RISK_LEAD`), each with a `name`. ADMIN has exactly 10 permissions and ANALYST has the 5 that `model.md` §4 lists.

## Out of scope
- Password reset or change, email invitations, editing user names or emails, and deleting users.
- Editing role names or permissions. The catalog is fixed by migration.
- An audit log of admin actions.
- Revoking JWTs already issued to a deactivated or re-roled user. Tokens are stateless and expire in about 8 hours, and the issue's criteria are about later logins.
- A "last remaining admin" guard across different users. Only the self-lockout guard is required.
- Pagination of `GET /users`. The contract returns a plain array, so `PageResponse`/`PageParams` are not used here.
- Changes to `ApiExceptionHandler`'s generic behaviour, to `SecurityConfiguration`, to the other repos' docs, or to `factory/checks.sh` and `factory/config.json`.

## Assumptions
- **An unknown role code returns 400 through the existing unreadable-body handler**, so its `errors` entry is `body` and not `roles`. Reason: it's the existing project-wide behaviour for invalid enum values, and changing it is outside this task.
- **Creating a user in `@monedasegura.local` is rejected with 400.** Reason: `GET /users` hides that domain, so allowing it would let an admin create an invisible account.
- **The self-lockout guard only applies when the caller currently holds ADMIN.** Reason: the issue says "remove their own ADMIN role", which only makes sense when the caller has it.
- **The password is capped at 72 UTF-8 bytes.** Reason: Spring Security's BCrypt encoder rejects longer input, which would otherwise surface as a 500.
- **Duplicate role codes in a request are de-duplicated rather than rejected.** Reason: `user_role` is unique per (user, role), and the contract doesn't define an error for duplicates.
- **Roles kept across a PATCH keep their original `assigned_at`.** Reason: replacing the set should not rewrite when a still-held role was granted.
- **The system seed users are not special-cased on PATCH.** Reason: their `'!'` hash means they can never log in, whatever their flags.
- **No AGENTS.md change.** Reason: the `Endpoints` and `Auth in tests` conventions already describe what this task uses.
