DECISION: ACCEPT
RISK: high
SURFACES: security
RESCOPED: no

## Summary
- Accepted as written: JWT login, `GET /me`, permission-based security, RFC 9457 errors, shared paging and exception types, demo user seeder, and a test token helper.
- The contract already defines `/auth/login`, `/me`, `LoginResponse`, `User`, `Problem` and `PageMeta` in `monedasegura-infra`, so no docs change is needed first.
- The three follow-ups from the #7 security review (explicit inactive check, lowercase emails, no entity in responses) are part of the scope.
- Rated high risk because this is authentication and authorization for every later endpoint.

## Scope
Build:
- **Security setup.** Stateless Spring Security resource server with HS256 JWTs signed and verified with `security.jwt.secret: ${JWT_SECRET}`. Startup fails with a clear message if the secret is missing or shorter than 32 bytes. TTL comes from `security.jwt.ttl` (default 8h). Method security is on. Authorities are the unprefixed permission codes from the `permissions` claim. No sessions and no CSRF. Only `POST /auth/login` and `/actuator/health/**` are public. A missing, invalid, tampered or expired token returns 401, and a missing permission returns 403. Both are `application/problem+json` and come from a custom entry point and access-denied handler.
- **Token claims.** `sub` (user id), `email`, `name`, `roles`, `permissions`, `exp` = now + TTL.
- **`POST /auth/login` {email, password}.**
  - The email is trimmed and lowercased before lookup.
  - Inactive users are rejected by checking `active`. Do not rely on the hash failing to match.
  - The password is checked with BCrypt against `password_hash`.
  - Success returns 200 `LoginResponse` {accessToken, tokenType "Bearer", expiresAt, user}.
  - A wrong password, an unknown email and an inactive user all return the same 401 problem.
  - An empty or invalid body returns 400 with `errors`.
- **`GET /me`.** Returns the token's user read fresh from the database as the `User` DTO {id, fullName, email, active, roles, permissions}. `permissions` is the sorted union of the user's role permissions. No JPA entity or password hash appears in any response.
- **`CurrentUser` helper.** Gives later tasks the current user id from `sub`.
- **Error handling (`web`).** Bean-validation and malformed JSON return 400 with `errors: [{field, message}]`. `NotFoundException` maps to 404, `ConflictException` to 409, `BusinessForbiddenException` to 403 and `IdempotencyKeyReusedException` to 422. Define these exception classes here. Also add a generic `PageResponse<T>` {page, size, total, items}, matching `PageMeta` + `items`, with page/size validation (page ≥ 0, 1 ≤ size ≤ 100, default 20).
- **`DemoUserSeeder`.** Runs only when `demo.users-password` (`DEMO_USERS_PASSWORD`) is set. It creates the six listed active users with their roles and the BCrypt-hashed password, skips any email that already exists, and does nothing when the property is unset.
- **Test utility.** Creates a user with given roles and returns a valid bearer token, plus a test-only endpoint protected by a permission so the 403 path can be tested.
- **Tests.** Cover acceptance criteria 1 to 6 from the issue, including that `/actuator/health` stays public and `UP`.

Left out, as the issue says: `/users` and `/roles` administration, refresh tokens, logout, session tables and rate limiting. Tokens issued before a user is deactivated stay valid until they expire, and the code says so.

## Why
`decision-api.yaml` already specifies every shape this task returns: login (lines 53-80), `/me` (82-94), the shared error responses, `Problem` with `errors`, `PageMeta`, `LoginResponse` and `User`. `model.md` already defines `app_user.password_hash` as BCrypt, so this task is pure implementation against existing docs. The repo is still a skeleton apart from #7's schema work. This task is the security foundation that every later endpoint depends on. It is large but cohesive, and splitting it would leave a PR with authentication but no consistent error format, so it stays as one PR.

## Questions
