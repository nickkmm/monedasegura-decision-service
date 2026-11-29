STATUS: READY

# Build: JWT login, /me, permission-based security and RFC 9457 errors

## Summary
- A stateless JWT resource server (HS256, `JWT_SECRET` of at least 32 bytes, checked at startup). Permission codes are the authorities, with no `ROLE_` prefix.
- `POST /auth/login` and `GET /me` return DTOs only. Lookups use trimmed, lowercase emails. Inactive users are rejected explicitly. All three login failures return the same 401 problem.
- 401 and 403 responses are problem+json, both from the filter chain and from `@PreAuthorize`.
- New `web` package: an RFC 9457 advice, four exceptions, `PageResponse` and `PageParams`. `DemoUserSeeder` runs only when `DEMO_USERS_PASSWORD` is set.
- Round 1: everything in the spec is implemented, with 6 new test classes. `./mvnw -B verify` passes 35 tests. Draft PR #28 is open.

## Changes
- `pom.xml`: adds `spring-boot-starter-security` and `spring-boot-starter-security-oauth2-resource-server`, plus their `-test` starters. Versions come from the BOM.
- `src/main/resources/application.yml`: adds `security.jwt.secret: ${JWT_SECRET:}`, `security.jwt.ttl: 8h` and `demo.users-password: ${DEMO_USERS_PASSWORD:}`.
- `src/test/resources/config/application.yml`: the test-only JWT secret (labelled as such).
- `security/JwtProperties`: a `@ConfigurationProperties("security.jwt")` record. It throws `IllegalStateException("JWT_SECRET must be set to a secret of at least 32 bytes (UTF-8)")` when the secret is missing, blank or shorter than 32 bytes.
- `security/JwtConfiguration`: a `NimbusJwtEncoder` with `ImmutableSecret` and `NimbusJwtDecoder.withSecretKey(...).macAlgorithm(HS256)` with the default validators. It carries the comment that tokens are not revoked.
- `security/JwtTokenIssuer`: issues tokens with `sub`, `email`, `name`, `roles`, `permissions`, `iat`, `exp` = iat + ttl, and header `alg` HS256. It also has an overload that takes a custom issuedAt/expiresAt, for tests. It carries the comment that tokens are not revoked.
- `security/SecurityConfiguration`: one `SecurityFilterChain`, set up as follows.
  - Stateless, with CSRF, form login and basic auth disabled.
  - `POST /auth/login` and `/actuator/health`, `/actuator/health/**` are permitted; every other path needs authentication.
  - `oauth2ResourceServer().jwt()` uses a `JwtAuthenticationConverter` over the `permissions` claim with an empty prefix.
  - It sets `@EnableMethodSecurity` and the `BCryptPasswordEncoder` bean.
- `security/ProblemAuthenticationEntryPoint`, `ProblemAccessDeniedHandler` and `ProblemResponseWriter`: write the 401/403 `ProblemDetail` with the Boot `JsonMapper` as `application/problem+json`. They use a generic detail and never echo the token error. They are wired into both `exceptionHandling` and `oauth2ResourceServer`.
- `rbac/AuthController`: `POST /auth/login` (`@Valid @RequestBody LoginRequest`) and `GET /me`. `/me` returns 401 when the `sub` user no longer exists.
- `rbac/AuthService`: lowercases the email (`Locale.ROOT`) and fails unknown and inactive users explicitly. Those two cases still run BCrypt `matches` against a dummy hash generated at startup. All failures throw `BadCredentialsException("Invalid email or password")`.
- `rbac/UserDirectory`: builds the single `UserResponse`. Roles are sorted by name; permissions are the sorted, distinct union over the roles.
- `rbac/LoginRequest` (`@NotBlank @Email` email, trimmed in the compact constructor so that surrounding spaces don't fail `@Email`, and `@NotBlank` password), `LoginResponse` and `UserResponse`: DTO records.
- `rbac/CurrentUser`: a static `id()` that reads the JWT `sub` from the `SecurityContext`.
- `rbac/DemoUserSeeder`: an `ApplicationRunner` with `@Transactional`. It does nothing when the password is blank. Otherwise it creates each of the six users that is missing, active, with a lowercase email, a BCrypt hash and one `user_role` row. It never logs the password.
- `rbac/UserRoleRepository.findRoleCodesByUserId`, `RolePermissionRepository.findPermissionCodesByRoleCodes` and `RoleRepository.findByCode`: JPQL projections, so lazy loading cannot fail.
- `web/ApiExceptionHandler`: a `ResponseEntityExceptionHandler` advice.
  - These return 400 with `errors[{field, message}]`: `MethodArgumentNotValidException`, `HandlerMethodValidationException`, `ConstraintViolationException`, and `HttpMessageNotReadableException` (as `field: body`).
  - The four `web` exceptions return 404, 409, 403 and 422, with the message as `detail`.
  - `AccessDeniedException` returns 403 and `AuthenticationException` returns 401.
  - A catch-all returns 500 with a generic detail.
- `web/NotFoundException`, `ConflictException`, `BusinessForbiddenException`, `IdempotencyKeyReusedException`, `PageResponse<T>`, and `PageParams` (`@Min(0) page` default 0, `@Min(1) @Max(100) size` default 20, `toPageable()`).
- Tests (src/test only):
  - `rbac/TestAuth` (`@TestComponent`): creates users and mints normal or custom-expiry tokens with the production issuer.
  - `web/TestSupportController` (`@TestComponent`, imported explicitly).
  - `AuthControllerTests`, `MeControllerTests`, `SecurityErrorTests`, `ErrorHandlingTests`, `JwtSecretValidationTests` and `DemoUserSeederTests`.
- `README.md`: `JWT_SECRET`, `DEMO_USERS_PASSWORD`, the test secret file, and curl examples for `/api/v1/auth/login` and the `Authorization: Bearer` header. `AGENTS.md`: two bullets on `CurrentUser`, the `web` exceptions, `PageParams`/`PageResponse` and `TestAuth`.

## Acceptance criteria
1. [x] ANALYST login returns 200 JSON, `tokenType` "Bearer", the 5 sorted permissions, the decoded claims, and `expiresAt` = `exp` ≈ now + 8 h. `AuthControllerTests.logsInWithCorrectCredentials` passes; the run of `./mvnw -B verify -Dtest=AuthControllerTests` reported "Tests run: 5, Failures: 0".
2. [x] A mixed-case email with surrounding spaces returns 200: `AuthControllerTests.logsInWithAMixedCaseEmailAndSurroundingSpaces` (`"  Camilo.X<id>@Example.CO "` against `camilo.x<id>@example.co`).
3. [x] A wrong password, an unknown email and an inactive user all return 401 problem+json with `status` 401, `title` "Unauthorized" and `detail` "Invalid email or password": `rejectsWrongPasswordUnknownEmailAndInactiveUserTheSameWay`.
4. [x] `{}` returns 400 problem+json whose `errors` include `email` and `password`; a malformed body returns 400 with `errors[0].field = body`: `rejectsAnEmptyBodyWithFieldErrors` and `rejectsAMalformedBodyWithAnError`.
5. [x] No login or `/me` response contains `passwordHash` or `$2`: `assertNoSecrets` runs on the login 200/401 responses and on the `/me` 200/401 responses.
6. [x] RISK_LEAD `/me` returns 200 with `[RISK_LEAD]` and the 7 sorted permissions. A missing token, a tampered signature and an expired token (from `TestAuth.bearer(id, issuedAt, expiresAt)`, which expired 1 h ago) each return 401 problem+json. A deleted user also returns 401. All 5 tests in `MeControllerTests` pass.
7. [x] An AUDITOR on the `USER_ADMIN` test endpoint gets 403 problem+json with `status` 403, and an ADMIN gets 200: both tests in `SecurityErrorTests` pass.
8. [x] The four exceptions return 404/409/403/422 problem+json. `size=0`, `size=101` and `page=-1` return 400 problem+json whose `errors` name the parameter. No parameters returns 200 with exactly the keys `page`, `size`, `total` and `items`, and `page` 0, `size` 20. All 8 runs in `ErrorHandlingTests` pass.
9. [x] With `ApplicationContextRunner` on `JwtConfiguration`, a 31-byte or empty secret makes the context fail with a root cause containing `JWT_SECRET` and `32 bytes`, and a 32-byte secret starts: all 3 tests in `JwtSecretValidationTests` pass.
10. [x] With a password, the seeder creates the 6 users, active, with the listed role and a matching password. A second run leaves 6 users and 6 `user_role` rows. A blank, null or absent password creates nothing; the absent case is the startup run in the test context. Both tests in `DemoUserSeederTests` pass.
11. [x] `HealthEndpointTests` is unchanged and passes over real HTTP without a token: 200 with `"status":"UP"`.
12. [x] `git grep -n -i "secret\|password" -- src/main` shows only the `${JWT_SECRET:}` and `${DEMO_USERS_PASSWORD:}` placeholders, field and parameter names, the error message text, comments and BCrypt `PasswordEncoder` usage. No secret value appears.
13. [x] `README.md` mentions `JWT_SECRET`, `DEMO_USERS_PASSWORD` and `/api/v1/auth/login`. `AGENTS.md` mentions `CurrentUser`, `PageResponse` and `TestAuth`.

## Validation
- `bash factory/checks.sh` (`./mvnw -B verify`) from the worktree: **passed**, 35 tests, 0 failures, 0 errors.
- `./mvnw -B verify -Dtest=AuthControllerTests`: **passed** (5 tests).
- `git grep -n -i "secret\|password" -- src/main`: reviewed; there are no hard-coded values.
- `git status --porcelain`: empty after the commits.
- This service has no UI, so there was no browser check. The behaviour visible over HTTP is covered by MockMvc through the full filter chain, using the `/api/v1` context path, and by the real-port `HealthEndpointTests`.

## Log
### Round 1
- Implemented the spec in 5 commits: security, web, rbac, tests and docs. Pushed `factory/002-add-jwt-login-me` and opened draft PR #28 against `develop`.
- Decisions:
  - Security code lives in a new `security` package. `JwtTokenIssuer` takes the `rbac.UserResponse`.
  - Controller-raised login and `/me` failures are `BadCredentialsException`, and the advice maps them to 401 with their message.
  - `LoginRequest` trims the email in its compact constructor so that `@Email` accepts surrounding spaces. `AuthService` lowercases it.
  - The inactive branch also runs the dummy BCrypt check, so timing doesn't separate inactive accounts from other failures.
  - The dummy hash is generated at startup rather than hard-coded.
  - `DemoUserSeederTests` builds the seeder directly with a password inside a rolled-back test transaction. The context's own startup run, with no password, is the absent case.
- Note for review: the two new `AGENTS.md` bullets sit inside the `<!-- factory:start ... managed by monedasegura-infra factory/bin/install -->` block, in the repo-specific subsection the spec names. A future reinstall from infra could overwrite them.
