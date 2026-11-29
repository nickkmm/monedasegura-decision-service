STATUS: READY

# Build: User and role administration endpoints

## Summary
- Adds `GET /users`, `POST /users`, `PATCH /users/{userId}` and `GET /roles`, each guarded by `hasAuthority('USER_ADMIN')`.
- Create normalizes the email, blocks the reserved `@monedasegura.local` domain, returns 409 on case-insensitive duplicates, and limits the password to 10 characters minimum and 72 UTF-8 bytes maximum.
- PATCH replaces the role set (kept rows keep `assigned_at`) or sets `active`. The self-lockout guard returns 403.
- Responses use DTOs only, with no password hash. 12 new integration tests, and `./mvnw -B verify` is green (64 tests).
- Draft PR #34.

## Changes
- `rbac/UserAdminController.java` (new): the four handlers, each with `@PreAuthorize("hasAuthority('USER_ADMIN')")`. POST returns 201 through `@ResponseStatus`. PATCH passes `CurrentUser.id()` to the service.
- `rbac/UserAdminService.java` (new):
  - `list`, `roles`, `create` and `update`.
  - Create checks `existsByEmailIgnoreCase`, then calls `saveAndFlush` inside a try, which turns a `DataIntegrityViolationException` into a `ConflictException`. It saves one `user_role` per distinct role.
  - Update returns 404 for an unknown id and applies the self-guard before changing anything. When it replaces roles it deletes the unwanted rows, flushes, then inserts the missing ones.
  - Roles are sorted by code, and each role's permissions come sorted and distinct from `findPermissionCodesByRoleCodes`.
- `rbac/CreateUserRequest.java` (new): bean validation per the spec. The email is trimmed in the compact constructor. A `@Pattern` rejects the `@monedasegura.local` domain, case-insensitively, as a field error on `email`.
- `rbac/UpdateUserRequest.java` (new): optional `roles` (`@Size(min = 1)` with `@NotNull` elements) and optional `Boolean active`. An `@AssertTrue isAnyChange()` turns `{}` into a 400.
- `rbac/MaxUtf8Bytes.java` (new): a constraint plus validator that caps a string's UTF-8 byte length. It is used for the 72-byte BCrypt limit, and its error field is `password`.
- `rbac/RoleResponse.java` (new): the contract's `Role` record.
- `rbac/AppUserRepository.java`: adds `existsByEmailIgnoreCase` and `findAllOutsideSystemDomain()` (a JPQL query that skips `%@monedasegura.local`, ordered by `fullName, email`).
- `rbac/UserRoleRepository.java`: adds `findByUserId`.
- `src/test/.../rbac/UserAdminControllerTests.java` (new): 12 tests.
- No migration was added, and V1/V2 are untouched.

## Acceptance criteria
1. [x] An admin creates a user who can log in: `anAdminCreatesAUserWhoCanLogIn`.
   - It posts a mixed-case email with surrounding spaces and a duplicated RISK_LEAD role, and gets 201.
   - The body has the id, the lowercased email, `active: true`, `roles: [RISK_LEAD]` and the 7 sorted RISK_LEAD permissions.
   - Login then returns 200, and `GET /users` contains the user with the same permissions.
   - `assertNoSecrets` passes on both responses.
2. [x] A case-only duplicate email returns 409 problem+json: `rejectsAnEmailThatDiffersOnlyInCase`.
3. [x] A 9-character password returns 400 with `field = password`: `rejectsAShortPassword`. A 74-byte password (37 × `ñ`) also returns 400 on `password`: `rejectsAPasswordLongerThan72Bytes`.
4. [x] An unknown role returns 400 with a non-empty `errors` array, `roles: []` returns 400 on `roles`, and `@MonedaSegura.local` returns 400 on `email`: `rejectsAnUnknownRoleNoRolesAndTheReservedDomain`.
5. [x] PATCH on a random UUID returns 404 problem+json, and `{}` returns 400 with a non-empty `errors` array: `rejectsAnUnknownUserAnEmptyPatchAndAMalformedId`. The same test also checks that a malformed UUID returns 400 and `roles: []` returns 400.
6. [x] `{"active": false}` returns 200 with `active: false`, and login then returns 401: `deactivatesAUserWhoThenCannotLogIn`.
7. [x] Replacing roles: `replacesTheRolesOfAUser`.
   - `{"roles": ["AUDITOR"]}` on an ANALYST+AUDITOR user returns 200.
   - The AUDITOR row keeps its original `assigned_at`, checked through JDBC.
   - A fresh login followed by `/me` shows `[AUDITOR]` and `CASE_READ, DASHBOARD_READ, MODEL_READ, RULE_READ`.
8. [x] Permission and token checks: `requiresTheUserAdminPermission`.
   - An ANALYST token gets 403 problem+json on all four endpoints.
   - The PATCH target is unchanged in the database (still active, still AUDITOR).
   - No token gets 401 on `GET /users` and `GET /roles`.
9. [x] Self-lockout guard: `anAdminCannotLockThemselfOut`.
   - Self `{"active": false}` returns 403, and self `{"roles": ["ANALYST"]}` returns 403.
   - `/me` still shows the admin as active with `[ADMIN]`.
   - Self `{"roles": ["ADMIN", "ANALYST"]}` is allowed.
10. [x] `GET /users` has no `@monedasegura.local` email (the seeded ones exist in the DB) and returns three users created out of order sorted by `fullName`: `listsUsersSortedByNameWithoutSystemUsers`.
11. [x] `GET /roles` returns exactly `ADMIN, ANALYST, AUDITOR, DATA_SCIENTIST, RISK_LEAD`, each with a name. ADMIN has 10 sorted, distinct permissions, and ANALYST has `CASE_READ, CASE_RESOLVE, DASHBOARD_READ, MODEL_READ, RULE_READ`: `listsTheRoleCatalog`.

## Validation
- `./mvnw -B -q test -Dtest=UserAdminControllerTests`: passed (12 tests, 0 failures).
- `bash factory/checks.sh` (`./mvnw -B verify`) from the worktree: exit 0, BUILD SUCCESS, 64 tests, 0 failures.
- No UI in this task, so I didn't start a dev server or use a browser.

## Log
### Round 1
- Ran on branch `factory/007-add-user-and-role`. Built the spec's requirements 1-9 in two commits: the endpoints, then the tests.
- Pushed the branch and opened draft PR #34 against `develop`.
- No protected files were touched.
- Not tested: the `DataIntegrityViolationException` race path in create, which can't be reproduced deterministically in a MockMvc test. The code handles it with `saveAndFlush` inside a try/catch.
