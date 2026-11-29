ESCALATE

## Summary
- Round 1 adds stateless HS256 JWT security, `POST /auth/login`, `GET /me`, 401/403 and error responses as problem+json, shared `web` exceptions and `PageResponse`, `DemoUserSeeder`, and the `TestAuth` helper.
- Gate passed (`./mvnw -B verify`, 35 tests, 0 failures). The code and security reviews both returned PASS with no findings.
- All 13 acceptance criteria are met and the change stays inside intake's Scope. No migration was added and V1/V2 are unchanged.
- It still needs a person to check it because it is JWT and authentication code, adds four Spring Security starters to `pom.xml`, and reads two environment variables (`JWT_SECRET`, `DEMO_USERS_PASSWORD`).

## Why
The work is complete and well tested, and I found no defect. Project rules say any change that touches JWT handling, permissions, auth, a new dependency or an environment variable needs a person to review it before merging. This one touches all of them, so it has to wait for that review even though every automated check passed.

## Acceptance criteria
1. ANALYST login returns 200 with the right claims, the 5 permissions and an 8 h expiry: met. I read `AuthControllerTests.logsInWithCorrectCredentials` myself. It decodes the token with the app's `JwtDecoder` and checks `sub`, `email`, `name`, `roles`, `permissions`, `alg` HS256, and that `expiresAt` equals `exp` within 1 minute of now + 8 h. checks.log shows 5/5 passing.
2. Mixed-case email with surrounding spaces returns 200: met. `LoginRequest` trims the email, `AuthService` lowercases it with `Locale.ROOT`, and the test passes.
3. Wrong password, unknown email and inactive user give the same 401 problem: met. All three throw the same `BadCredentialsException("Invalid email or password")`, and the inactive case is checked explicitly.
4. `{}` and a malformed body return 400 with `errors`: met (two passing tests).
5. No `passwordHash` or `$2` in login or `/me` responses: met. `assertNoSecrets` runs on both, and responses are DTOs only.
6. `/me` for RISK_LEAD returns the 7 permissions; a missing, tampered or expired token returns 401: met (5/5 in `MeControllerTests`).
7. AUDITOR gets 403 problem+json and ADMIN gets 200 on the `USER_ADMIN` test endpoint: met (2/2).
8. The four exceptions return 404/409/403/422, paging rejects bad values with 400, and the defaults are page 0, size 20: met (8/8).
9. A 31-byte or empty secret fails with a message naming `JWT_SECRET`, and a 32-byte secret starts: met (3/3). The failed-binding warnings are visible in checks.log.
10. The seeder creates the 6 users, a second run adds nothing, and a blank or absent password creates nothing: met (2/2).
11. Health stays public and `UP`: met. `HealthEndpointTests` is unchanged and passes.
12. No hard-coded secret in `src/main`: met. I ran the `git grep` myself and it shows only the `${JWT_SECRET:}` and `${DEMO_USERS_PASSWORD:}` placeholders, field names, the error message and BCrypt usage.
13. README and AGENTS.md documentation: met.

## For the human
Recommendation: don't merge yet

Nothing is broken. A person has to sign this off because it is the authentication and authorization base for every later endpoint, it adds dependencies, and it reads environment variables. Please check:

1. **Security setup**: `src/main/java/com/monedasegura/decision/security/SecurityConfiguration.java`.
   - Only `POST /auth/login` and `/actuator/health/**` are public.
   - Authorities come from the `permissions` claim with no prefix.
   - It is stateless and CSRF is off.
2. **JWT handling**:
   - `security/JwtConfiguration.java`: HS256 only, default `exp` validation.
   - `security/JwtProperties.java`: secret of at least 32 bytes.
   - `security/JwtTokenIssuer.java`: the claims.
3. **Login**: `rbac/AuthService.java`.
   - The same 401 for every failure.
   - A dummy BCrypt check for unknown and inactive users.
4. **Dependencies**: `pom.xml` adds `spring-boot-starter-security`, `spring-boot-starter-security-oauth2-resource-server` and their `-test` starters. Versions come from the Boot BOM.
5. **Environment variables**: `src/main/resources/application.yml` reads `JWT_SECRET` (required) and `DEMO_USERS_PASSWORD` (optional). Both are already wired in `monedasegura-infra/docker-compose.yml` and `.env.example`, so the infra repo needs no change.

Notes from the security review to accept or turn into follow-up issues:
- **Passwords longer than 72 bytes.** BCrypt only uses the first 72 bytes. Depending on the Spring Security version, a longer password at login may cause a 500 instead of a 401. A possible fix is `@Size(max = 72)` on `LoginRequest.password`.
- **No rate limit or lockout on `/auth/login`.** This is out of scope for this task, but needs tracking before any public deployment.
- **Demo users share one password.** All six, ADMIN included, get the same `DEMO_USERS_PASSWORD`. Keep it empty outside demo environments.
- **Deactivated users keep access until the token expires.** A deactivated user, or one whose roles were removed, keeps their token's permissions for up to 8 h. This is stateless by design (model.md §4) and the code documents it.
- **Login 401 detail.** `ApiExceptionHandler.handleAuthentication` puts the exception message into `detail`. That is safe today, but later code must not throw `AuthenticationException`s whose messages carry internal detail.
- **AGENTS.md bullets may be overwritten.** The two new bullets sit inside the factory-managed block, so a future reinstall from infra could overwrite them.
