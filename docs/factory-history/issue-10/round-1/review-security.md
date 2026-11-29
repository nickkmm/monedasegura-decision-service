VERDICT: PASS

## Summary
- This round adds `GET/POST /users`, `PATCH /users/{userId}` and `GET /roles` in `rbac`. Each handler is guarded by `@PreAuthorize("hasAuthority('USER_ADMIN')")`. No check is done by role.
- Every response is a DTO (`UserResponse`, `RoleResponse`), so the password hash never reaches the client. The tests run `assertNoSecrets` on the create, list and PATCH responses.
- Passwords are hashed with the existing BCrypt `PasswordEncoder` and capped at 72 UTF-8 bytes, so long input gets a 400 instead of a 500. Emails are trimmed and lowercased, and duplicates are rejected case-insensitively with a 409, including the race on the unique index.
- The self-lockout guard runs before anything is changed. It uses `CurrentUser.id()` from the JWT `sub` and checks the caller's current ADMIN role in the database.
- The change adds no dependencies, secrets, migrations or changes to `SecurityConfiguration`.

## Findings
None.

## Notes
- **Stale tokens after a demotion.** A user who is deactivated or loses USER_ADMIN keeps their current JWT until it expires (about 8 h). During that time they can keep calling these endpoints, and could even grant themselves ADMIN again. The spec puts token revocation out of scope. A later task could re-check `active` and the permissions in the database for USER_ADMIN operations, or add a token version claim.
- **No last-admin guard.** Any USER_ADMIN holder can deactivate or demote every other admin. The spec puts this out of scope, but it is worth tracking.
- **Seed users can be edited.** PATCH can reactivate the seeded `@monedasegura.local` system users or change their roles. They still can't log in, because their `'!'` hash never matches in BCrypt. They also don't appear in `GET /users`.
- **Error details.** A `DataIntegrityViolationException` is turned into a generic 409 message, so no SQL or constraint details leak. The 404 and 403 messages don't echo ids or emails.
- **No audit log.** Admin actions are not logged. The spec puts an audit trail out of scope, but it would help with accountability on these privileged endpoints.
