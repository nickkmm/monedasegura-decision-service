# JWT login, /me, permission-based security and RFC 9457 errors

> Issue #8: Add JWT login, /me, permission-based security and RFC 9457 errors

## Summary
- Intake accepted the issue as written (high risk, security surface). The three follow-ups from the #7 security review are in scope: an explicit inactive-user check, lowercase emails, and no entity in any response.
- The work is a stateless Spring Security resource server with HS256 JWTs from `JWT_SECRET`, plus `POST /auth/login` and `GET /me` in `rbac`. 401 and 403 responses are problem+json.
- A `web` package holds the shared error handling, the exception types, `PageResponse<T>` and paging validation that later tasks will reuse.
- The PR adds `DemoUserSeeder` (it runs only when `DEMO_USERS_PASSWORD` is set), a test token helper and a test-only controller, so the 403, paging and error paths can be tested.
- Every existing test must keep passing with security switched on. Tests get their secret from a test-only config file.

## Context
- **Shared spec.** It lives at `C:/Users/nicol/OneDrive/Documentos/icesi/securemoney/monedasegura-infra/docs/`. If anything disagrees, the docs win.
  - `api/decision-api.yaml`:
    - `/auth/login` (lines ~53-80) is `security: []` and returns 200 `LoginResponse`, 400 `BadRequest` or 401 problem.
    - `/me` (lines ~82-94) returns 200 `User` or 401.
    - `components/responses` (~786-822) defines `BadRequest`, `Unauthorized`, `Forbidden`, `NotFound`, `IdempotencyKeyReused` and `Conflict`, all `application/problem+json`.
    - `components/parameters` `Page` and `Size` (~757-764): page ≥ 0 with default 0; 1 ≤ size ≤ 100 with default 20.
    - `components/schemas` (~843-892): `Problem` {type, title, status, detail, errors[{field, message}]}, `PageMeta` {page, size, total}, `LoginResponse` {accessToken, tokenType const "Bearer", expiresAt, user}, `User` {id, fullName, email, active, roles: RoleCode[], permissions: PermissionCode[]}.
    - Paginated lists are `allOf: [PageMeta] + items`, for example at line ~213.
  - `model.md` §4 (line ~342): the JWT is signed by this service, lasts about 8 h and carries the permissions as claims. There is no session table and no refresh token.
  - `model.md` §2: `app_user.password_hash` is BCrypt.
  - `../monedasegura-infra/docker-compose.yml` (line ~128) already passes `JWT_SECRET` and `DEMO_USERS_PASSWORD` (default empty) to this service, and `.env.example` documents both. No infra change is needed.
- **Worktree today.** The repo has #7's schema work and nothing more.
  - `pom.xml`: Boot 4.1.2 parent, modular starters (`spring-boot-starter-webmvc`, `-data-jpa`, `-flyway`, `-validation`, `-actuator`) and their `-test` counterparts, plus Testcontainers Postgres. There is no security dependency yet.
  - `src/main/resources/application.yml`: context path `/api/v1`, `ddl-auto: validate`, actuator `health,info` with probes.
  - `src/main/java/com/monedasegura/decision/rbac/` has these entities:
    - `AppUser` (id, fullName, email, passwordHash, active, createdAt)
    - `Role` (code `RoleCode`, name)
    - `Permission` (code `PermissionCode`, description)
    - `UserRole` (user, role, both LAZY)
    - `RolePermission` (role, permission, both LAZY)
  - Repositories in the same package: `AppUserRepository` (only `findByEmail`), plus `RoleRepository`, `UserRoleRepository`, `RolePermissionRepository` and `PermissionRepository`, which have no custom queries. The enums `RoleCode` and `PermissionCode` match the contract.
  - `src/main/resources/db/migration/V2__seed_rbac_and_rules.sql`:
    - It seeds 10 permissions, 5 roles, and the role-permission grants (ANALYST 5, RISK_LEAD 7, DATA_SCIENTIST 5, AUDITOR 4, ADMIN 10).
    - It also seeds two inactive system users with password hash `'!'`: `seed.author@monedasegura.local` and `seed.approver@monedasegura.local`.
    - `app_user.email` is `UNIQUE` and case-sensitive (V1).
  - Tests in `src/test/java/com/monedasegura/decision/`:
    - `TestcontainersConfiguration` is the shared Postgres `postgres:16.6-alpine` `@ServiceConnection`.
    - `DecisionServiceApplicationTests`, `HealthEndpointTests` (JDK `HttpClient` on `RANDOM_PORT`, GET `/api/v1/actuator/health`), `SchemaMigrationTests` and `PersistenceRepositoryTests`.
    - None of them sets a JWT secret today, and there is no `src/test/resources` folder.
- **Checks.** `factory/checks.sh` runs `./mvnw -B verify`. CI also runs `docker build`. The `Dockerfile` packages with `-DskipTests` and its healthcheck hits `/api/v1/actuator/health`, so that path must stay public.
- **Docs to update.** `README.md` (Run section) and `AGENTS.md` (the repo-specific factory section).

## Requirements

### Dependencies and configuration
1. Add to `pom.xml`, with versions managed by the Boot 4.1 BOM and no explicit versions:
   - the Boot 4 security starter and the OAuth2 resource-server starter (the module starter names Boot 4.1 manages, which pull in `spring-security-oauth2-jose` / Nimbus);
   - their test counterparts (`spring-security-test` through the Boot 4 `-test` starter for security).
2. Add to `src/main/resources/application.yml`:
   ```yaml
   security:
     jwt:
       secret: ${JWT_SECRET:}
       ttl: 8h
   demo:
     users-password: ${DEMO_USERS_PASSWORD:}
   ```
   Commit no secret value anywhere under `src/main`.
3. Bind `security.jwt.*` to a typed properties class in the security code, for example a `JwtProperties` record with `secret` and a `Duration ttl`. At startup, if the secret is missing, blank or shorter than 32 bytes (UTF-8), throw an exception whose message names both `JWT_SECRET` and the 32-byte minimum. The application context must then fail to start.
4. Add `src/test/resources/config/application.yml` with a test-only secret of at least 32 bytes under `security.jwt.secret`. It is clearly labelled as a test value. Boot loads `classpath:/config/application.yml` in addition to the main file, so every existing test gets it. All existing tests keep passing unchanged except for the setup they need.

### Security (new package `com.monedasegura.decision.security`, or inside `rbac` if the builder prefers; one place)
5. Configure one `SecurityFilterChain`:
   - stateless (`SessionCreationPolicy.STATELESS`), CSRF disabled, no form login, no HTTP basic;
   - `oauth2ResourceServer().jwt()`;
   - permit `POST /auth/login` and `/actuator/health/**`, including `/actuator/health` itself;
   - require authentication for everything else.
   Matchers are relative to the servlet context path, so the public URLs are `/api/v1/auth/login` and `/api/v1/actuator/health`.
6. Enable method security with `@EnableMethodSecurity`.
7. Provide a `JwtEncoder` and a `JwtDecoder` built from the secret as an HMAC-SHA256 key: `NimbusJwtEncoder` with `ImmutableSecret`, and `NimbusJwtDecoder.withSecretKey(...).macAlgorithm(MacAlgorithm.HS256)`. The decoder must reject any other algorithm, a bad signature and an expired `exp`, using the default validators.
8. Use a `JwtAuthenticationConverter` whose authorities are the `permissions` claim with an empty authority prefix, so `hasAuthority('RULE_APPROVE')` works. No `ROLE_` authorities are derived from `roles`.
9. Issued token claims:
   - `sub` = user id (UUID string)
   - `email`
   - `name` = fullName
   - `roles` = array of role codes
   - `permissions` = array of permission codes, sorted and de-duplicated union over the user's roles
   - `iat` = now
   - `exp` = now + `security.jwt.ttl`
   - header `alg` = `HS256`
10. Add a custom `AuthenticationEntryPoint`, used both by `exceptionHandling` and by `oauth2ResourceServer`. It writes 401 with `Content-Type: application/problem+json` and a `Problem` body with `title` and `status` = 401. A missing, malformed, tampered or expired token gets this same response, and the token-error details from the bearer filter are not echoed back.
11. Add a custom `AccessDeniedHandler` that writes 403 `application/problem+json` the same way. A `@PreAuthorize` denial raised inside a controller must also end as 403 problem+json and never as 500 (see requirement 21).
12. Add a `CurrentUser` helper (for example a `@Component` or static utility in `rbac`) that returns the current user's `UUID` from the JWT `sub` claim in the `SecurityContext`. Later tasks will use it.
13. Add a code comment where tokens are issued or validated stating that deactivating a user does not revoke tokens already issued: they stay valid until `exp`, because the design is stateless (model.md §4).

### Endpoints (`rbac` package)
14. `POST /auth/login` takes the request record `{email, password}`, both `@NotBlank`, with email also `@Email`, validated with `@Valid`.
    - The email is trimmed and lowercased with `Locale.ROOT` before lookup.
    - Reject the login if the user is not found, if `active` is false (checked explicitly, before and independent of the password check), or if `BCryptPasswordEncoder.matches` fails.
    - All three failures return the same 401 `application/problem+json` with the same `title` and `detail` (for example "Invalid email or password").
    - When the email is unknown, still run a BCrypt `matches` against a fixed dummy hash, so response time does not reveal whether an account exists.
    - Success returns 200 `application/json` `LoginResponse` {accessToken, tokenType: "Bearer", expiresAt (ISO 8601 instant equal to the token's `exp`), user: `User` DTO}.
15. `GET /me` reads the user by the token's `sub` fresh from the database and returns 200 `User` {id, fullName, email, active, roles, permissions}.
    - `roles` are the user's role codes, sorted.
    - `permissions` are the sorted, de-duplicated union of those roles' permission codes.
    - If the user no longer exists, return 401 problem+json.
16. Response bodies are DTO records (for example `UserResponse` / `LoginResponse`). No JPA entity is ever serialized, and no response contains `passwordHash` or any hash.
17. Add the repository query methods needed to load a user's roles and their permissions, for example on `UserRoleRepository`, `RolePermissionRepository` and `RoleRepository.findByCode(RoleCode)`.
    - Use fetch joins or projections so no lazy-loading error occurs with `open-in-view: false`.
    - No new migration: the schema is unchanged.
18. A single service, for example `UserDirectory` or `AuthService`, builds the `User` DTO, so login and `/me` return the same shape.

### Errors and paging (`com.monedasegura.decision.web`)
19. Define these unchecked exceptions in `web`, each with a message constructor: `NotFoundException`, `ConflictException`, `BusinessForbiddenException` and `IdempotencyKeyReusedException`.
20. Add one `@RestControllerAdvice`, extending `ResponseEntityExceptionHandler` or equivalent, that returns Spring `ProblemDetail` bodies with `Content-Type: application/problem+json`:
    - `MethodArgumentNotValidException`, `HandlerMethodValidationException` / `ConstraintViolationException` (parameter validation) and `HttpMessageNotReadableException` (malformed or empty JSON) return 400. They add an `errors` property, an array of `{field, message}`. For malformed JSON with no field, use a single entry with field `body`.
    - `NotFoundException` → 404, `ConflictException` → 409, `BusinessForbiddenException` → 403 and `IdempotencyKeyReusedException` → 422. Each uses the exception message as `detail`.
21. The advice must not turn Spring Security exceptions into 500s:
    - `AccessDeniedException` / `AuthorizationDeniedException` → 403 problem+json;
    - `AuthenticationException` → 401 problem+json.
    If the builder adds a catch-all `Exception` handler, it returns 500 problem+json with a generic `detail` and no stack trace or exception message.
22. Add a generic `record PageResponse<T>(int page, int size, long total, List<T> items)`, which serializes to `PageMeta` + `items`. Add a paging helper, for example `record PageParams(int page, int size)` with a `toPageable()`, or annotated controller parameters with `@Min`/`@Max`.
    - `page` defaults to 0 and `size` to 20.
    - `page < 0`, `size < 1` or `size > 100` returns 400 problem+json with `errors` naming the parameter.

### Demo users
23. Add `DemoUserSeeder implements ApplicationRunner` in `rbac`.
    - When `demo.users-password` is blank or absent, it does nothing.
    - Otherwise it creates each of these users only if its email does not already exist:

      | Name | Role | Email |
      |---|---|---|
      | Valentina Ríos | ADMIN | `valentina.rios@monedasegura.co` |
      | Laura Méndez | RISK_LEAD | `laura.mendez@monedasegura.co` |
      | Diego Salazar | RISK_LEAD | `diego.salazar@monedasegura.co` |
      | Camilo Torres | ANALYST | `camilo.torres@monedasegura.co` |
      | Laura Cárdenas | DATA_SCIENTIST | `laura.cardenas@monedasegura.co` |
      | Mateo Rojas | AUDITOR | `mateo.rojas@monedasegura.co` |

    - Each user is active, has its email stored in lowercase and the password BCrypt-hashed, and gets one `user_role` row for the listed role.
    - It runs in a transaction and never logs the password.
24. Provide one `PasswordEncoder` bean (`BCryptPasswordEncoder`), used by login and by the seeder.

### Test support (src/test only)
25. Add a reusable test helper, for example `src/test/java/com/monedasegura/decision/rbac/TestAuth.java`, importable with `@Import`.
    - It creates an active user with a unique lowercase email, a known password and the given `RoleCode...`, then returns a valid `Bearer` token, or the token plus the user id.
    - It can also mint a token with a custom expiry, so expired-token tests are possible.
    - It reuses the production token issuer and encoder.
26. Add a test-only controller under `src/test/java` with:
    - an endpoint protected by `@PreAuthorize("hasAuthority('USER_ADMIN')")`;
    - endpoints that throw each of the four `web` exceptions;
    - an endpoint that accepts validated page/size parameters and returns a `PageResponse`.
    It is used only to test the 403, error-mapping and paging behaviour.

### Tests
27. Add the test classes listed in the acceptance criteria. All of them use the shared `TestcontainersConfiguration`. Kafka, Redis and the scoring-service are not needed.

### Docs
28. `README.md`:
    - document that `JWT_SECRET` (at least 32 bytes) is required to start the app;
    - document that `DEMO_USERS_PASSWORD` optionally seeds the six demo users;
    - show `POST /api/v1/auth/login` and sending `Authorization: Bearer <token>`;
    - say that tests use the secret in `src/test/resources/config/application.yml`.
29. `AGENTS.md` (repo-specific factory section): add a short note that:
    - endpoints get the current user from `CurrentUser`;
    - errors are thrown as the `web` exceptions;
    - lists return `PageResponse`;
    - tests obtain tokens through the `TestAuth` helper (or its final name) and test 403 paths with a user lacking the permission.

## Acceptance criteria
1. `AuthControllerTests` (Testcontainers, full filter chain):
   - Correct credentials for a user with role ANALYST return 200 `application/json` with `tokenType` "Bearer" and a `user` whose `permissions` equal `[CASE_READ, CASE_RESOLVE, DASHBOARD_READ, MODEL_READ, RULE_READ]`.
   - Decoding `accessToken` with the app's `JwtDecoder` gives `sub` = user id and the claims `email`, `name`, `roles` = `[ANALYST]`, and `permissions` equal to those five.
   - `expiresAt` and the token `exp` are within 1 minute of now + 8 h.
   - Verify: `./mvnw -B verify -Dtest=AuthControllerTests`.
2. In `AuthControllerTests`, logging in with the email in mixed case and surrounding spaces (for example `"  Camilo.X@Example.CO "` for a user stored as `camilo.x@example.co`) returns 200.
3. In `AuthControllerTests`, a wrong password, an unknown email and an inactive user with the correct password each return 401 with `Content-Type: application/problem+json`, `status` 401, and identical `title` and `detail` across the three cases.
4. In `AuthControllerTests`, an empty JSON body `{}` and a malformed body each return 400 `application/problem+json` with a non-empty `errors` array of `{field, message}`. For `{}`, `errors` includes the fields `email` and `password`.
5. In the login and `/me` tests, no response body contains the substrings `passwordHash` or `$2` (a BCrypt prefix).
6. `MeControllerTests`:
   - `GET /api/v1/me` with a valid token for a RISK_LEAD returns 200 `User` with `roles` `[RISK_LEAD]` and the 7 RISK_LEAD permissions sorted.
   - No `Authorization` header, a token with one signature character changed, and an expired token minted by the test helper each return 401 `application/problem+json`.
7. `SecurityErrorTests`, or tests in the same class:
   - An AUDITOR token calling the test controller's `USER_ADMIN` endpoint returns 403 `application/problem+json` with `status` 403.
   - An ADMIN token returns 200 on the same endpoint.
8. `ErrorHandlingTests` against the test controller:
   - the four exceptions return 404, 409, 403 and 422 respectively, each `application/problem+json`;
   - `size=0`, `size=101` and `page=-1` return 400 `application/problem+json` with `errors`;
   - no parameters returns 200 with `page` 0 and `size` 20 and the keys `page`, `size`, `total` and `items`.
9. `JwtSecretValidationTests` uses `ApplicationContextRunner`, or `SpringApplication` with the security configuration. A 31-byte secret and an empty secret both make the context fail, and the root-cause message contains `JWT_SECRET`. A 32-byte secret starts.
10. `DemoUserSeederTests`:
    - With a password set, running the seeder creates the six emails, each active, with the listed role, and the password matches through `PasswordEncoder.matches`.
    - Running it a second time leaves exactly six demo rows and no extra `user_role` rows.
    - With a blank or absent password, it creates no user.
11. In `HealthEndpointTests` (existing, unchanged assertions), GET `/api/v1/actuator/health` without a token returns 200 with `"status":"UP"`.
12. `src/main` contains no hard-coded JWT secret or demo password. Verify: `git grep -n -i "secret\|password" -- src/main` shows only property placeholders, field names and BCrypt usage.
13. `README.md` mentions `JWT_SECRET`, `DEMO_USERS_PASSWORD` and `/auth/login`. `AGENTS.md` mentions `CurrentUser`, `PageResponse` and the test token helper.

## Out of scope
- `/users` and `/roles` administration endpoints, refresh tokens, logout, session or token-revocation tables, rate limiting and account lockout.
- Any new Flyway migration, or edits to `V1__schema.sql` or `V2__seed_rbac_and_rules.sql`. That includes a case-insensitive unique index on email: lowercasing happens in code.
- Adding `@PreAuthorize` to endpoints other than `/me`, which needs only authentication, and the test controller. Business endpoints come in later tasks.
- Role-based checks (`hasRole`), `ROLE_` authorities, or a `UserDetailsService`-based form login.
- CORS configuration, an issuer or audience claim, key rotation, and asymmetric (RS256) keys.
- Any change to `../monedasegura-infra` (its compose file already passes both variables), `factory/checks.sh` or `factory/config.json`.
- Redis, Kafka or scoring-service wiring.

## Assumptions
- **The secret comes from `${JWT_SECRET:}`, defaulting to empty, rather than `${JWT_SECRET}`.** An unresolved placeholder gives a generic error. The empty default lets our own check fail with the clear message the issue asks for.
- **Test secret in `src/test/resources/config/application.yml`.** Boot loads it on top of the main `application.yml` without a profile, so every existing test gets it with no annotation changes.
- **Dummy BCrypt check on unknown emails.** This avoids user enumeration by timing. It is cheap and supports the issue's "same message for all three" intent.
- **A deleted user's token on `/me` returns 401, not 404.** The token no longer identifies a valid principal. An inactive user with an unexpired token still gets 200 (stateless, as the issue states).
- **`roles` and `permissions` are sorted in the token and in `User`.** The issue asks for sorted permissions. Sorting roles too keeps responses deterministic.
- **Malformed JSON reports `errors: [{field: "body", ...}]`.** The issue requires `errors` for every 400, and a parse error has no field name.
- **The security config package (`security` vs `rbac`) is left to the builder,** as long as it is one place. The issue only fixes the `rbac` and `web` packages for endpoints and errors.
- **Demo users are matched by exact lowercase email for idempotency.** All six emails are already lowercase.
