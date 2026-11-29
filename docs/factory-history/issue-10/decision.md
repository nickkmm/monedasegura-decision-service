ESCALATE

## Summary
- Adds `GET /users`, `POST /users`, `PATCH /users/{userId}` and `GET /roles` in `rbac`. Each one requires `hasAuthority('USER_ADMIN')`, and every response is a DTO, so the password hash is never returned.
- All 11 spec criteria are covered by 12 tests in `UserAdminControllerTests`. The round 1 gate passed (`./mvnw -B verify`, 64 tests green), and both the code review and the security review passed with no findings.
- The change stays in scope: no migration, no new dependency, no config, CI or `SecurityConfiguration` changes.
- I'm escalating because this code assigns roles, and so permissions, and activates or deactivates accounts. That is access and identity, so the project rules say a person checks it before merging.

## Why
The implementation looks correct and complete. I checked it against `decision-api.yaml` (paths, status codes, the `User` and `Role` shapes, plain arrays for both GET operations) and against the spec. But it is exactly the kind of change the gate rules send to a person: it decides who gets which permissions and who can log in. There are also two small places where the code does more than the contract text says.

## Acceptance criteria
1. Admin creates a user, the user logs in, `GET /users` lists them with their permissions, no secrets in the responses: met. Covered by `anAdminCreatesAUserWhoCanLogIn`, and the service maps through `UserDirectory.describe`.
2. A duplicate email that differs only in case returns 409: met. Covered by `rejectsAnEmailThatDiffersOnlyInCase`. The code lowercases the email, calls `existsByEmailIgnoreCase`, and also catches the race on the unique index.
3. A 9-character password returns 400 on `password`: met. Covered by `rejectsAShortPassword`, plus a separate test for the 72-byte cap.
4. Unknown role, `roles: []`, or the reserved domain returns 400 with `errors`: met. Covered by `rejectsAnUnknownRoleNoRolesAndTheReservedDomain`.
5. PATCH on an unknown id returns 404 and `{}` returns 400: met. `@AssertTrue isAnyChange` handles the empty body, and the test also checks a malformed UUID.
6. `{active:false}` makes the user's later logins return 401: met. Covered by `deactivatesAUserWhoThenCannotLogIn`.
7. `{roles:[AUDITOR]}` shows the AUDITOR permissions in `/me` on the next login: met. Covered by `replacesTheRolesOfAUser`, which also checks that a kept role keeps its `assigned_at`.
8. An ANALYST gets 403 on all four endpoints and a request with no token gets 401: met. Covered by `requiresTheUserAdminPermission`.
9. An admin can't deactivate themself or drop their own ADMIN role: met. I checked this one myself: `UserAdminService.update` runs the guard before changing anything, and `anAdminCannotLockThemselfOut` asserts both 403s and confirms through `/me` that the admin is still active with ADMIN.
10. `GET /users` hides `@monedasegura.local` users and is sorted by name: met. Covered by `listsUsersSortedByNameWithoutSystemUsers`, backed by a JPQL query with `ORDER BY fullName, email`.
11. `GET /roles` returns the 5 roles, ADMIN has 10 permissions and ANALYST has its 5: met. Covered by `listsTheRoleCatalog`.

## For the human
Recommendation: don't merge yet

The code itself looks ready to merge. The project rules ask for a person's check because it changes permissions: it assigns roles, and with them permissions, and it turns accounts on and off. Please check:

1. **Who can do what.** All four handlers use `@PreAuthorize("hasAuthority('USER_ADMIN')")`, and the self-lockout guard is in `update`. Look at `src/main/java/com/monedasegura/decision/rbac/UserAdminController.java` and `src/main/java/com/monedasegura/decision/rbac/UserAdminService.java`.
2. **Two places where the code goes beyond the contract.** Confirm you're fine with each, or update `monedasegura-infra/docs/api/decision-api.yaml` to say so:
   - `GET /users` leaves out the `@monedasegura.local` seed users. The issue asks for that, but the contract describes the response as "All users".
   - `POST /users` returns 400 for an email in `@monedasegura.local` and for a password over 72 UTF-8 bytes. The contract doesn't list either rule. See `CreateUserRequest.java` and `MaxUtf8Bytes.java`.
3. **Security notes that are out of scope but worth their own issues** (from `round-1/review-security.md`):
   - A JWT that was already issued keeps working for about 8 h after the user is deactivated or loses roles. In that time, a demoted USER_ADMIN could grant themself ADMIN again.
   - Nothing stops one admin from deactivating every other admin.
   - Admin actions leave no audit log.
4. **One untested path.** Turning the unique-index race into a 409 has no test, because it can't be reproduced reliably. You can see it by reading `create` in `UserAdminService.java`.

Tests: `src/test/java/com/monedasegura/decision/rbac/UserAdminControllerTests.java`.
