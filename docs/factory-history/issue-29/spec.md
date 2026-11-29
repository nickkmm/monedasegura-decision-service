# Serve the feature catalog at GET /features

> Issue #29: Serve the feature catalog at GET /features

## Summary
- Add one read-only endpoint, `GET /api/v1/features` (`listFeatures`), that returns `FeatureCatalog.all()` as a JSON array.
- The 20 entries are the 19 features in `docs/features.md` order, then `score`. The existing records already serialize to the contract's `FeatureDefinition` shape.
- The endpoint is guarded by `@PreAuthorize("hasAuthority('RULE_READ')")`. 401 and 403 responses come from the existing problem+json security handlers.
- The new code is one controller in the `feature` package plus a MockMvc test class that uses `rbac.TestAuth`. The catalog, `FeatureDefinition` and `FeatureService` do not change.

## Context
- Contract: `../monedasegura-infra/docs/api/decision-api.yaml`, path `/features` (operation `listFeatures`, `x-required-permission: RULE_READ`, 200 = array of `FeatureDefinition`, 401 `Unauthorized`, 403 `Forbidden`). The `FeatureDefinition` schema has required `name`, `type` (`number|integer|boolean|string`) and `description`, plus an optional `allowedValues` (string array). It has no default field.
- `src/main/java/com/monedasegura/decision/feature/FeatureCatalog.java`: `all()` returns an unmodifiable list. It holds the 19 vector features in `features.md` order, then `score` (number, "Model output between 0 and 1; usable in rules only"). `category` carries the 15 allowed values, ending in `unknown`.
- `src/main/java/com/monedasegura/decision/feature/FeatureDefinition.java`: a record with `name`, `type`, `description`, `allowedValues` (`@JsonInclude(NON_NULL)`) and `defaultValue` (`@JsonIgnore`). It already matches the contract.
- `src/main/java/com/monedasegura/decision/feature/FeatureType.java`: an enum that serializes to lowercase through `@JsonValue`.
- `src/main/java/com/monedasegura/decision/rbac/AuthController.java`: the existing `@RestController` pattern. Mappings are relative to the `/api/v1` context path, so `@GetMapping("/me")` serves `/api/v1/me`.
- `src/main/java/com/monedasegura/decision/security/SecurityConfiguration.java`: every request except login and health must be authenticated. JWT `permissions` claim values become authorities with no prefix, and `@EnableMethodSecurity` is on. `ProblemAuthenticationEntryPoint` and `ProblemAccessDeniedHandler` write the 401 and 403 problem+json responses.
- Tests: `src/test/java/com/monedasegura/decision/rbac/MeControllerTests.java` shows the pattern: `@SpringBootTest`, `@AutoConfigureMockMvc`, `@Import({ TestcontainersConfiguration.class, TestAuth.class })`, requests built with `get("/api/v1/...").contextPath("/api/v1")`, bodies read with the `tools.jackson` `JsonMapper`. `src/test/java/com/monedasegura/decision/web/SecurityErrorTests.java` shows how a 403 is asserted. `TestAuth.createUser()` with no role codes creates a user with no permissions. Every seeded role has `RULE_READ` (`V2__seed_rbac_and_rules.sql`).

## Requirements
1. Add a new `@RestController` in `com.monedasegura.decision.feature` (e.g. `FeatureController`) with `@GetMapping("/features")`. It returns `FeatureCatalog.all()` (`List<FeatureDefinition>`) unchanged.
2. Guard the method with exactly `@PreAuthorize("hasAuthority('RULE_READ')")`. Authorize by permission only, never by role.
3. The response is 200 `application/json`: an array of 20 objects in `FeatureCatalog.all()` order. Each object has `name`, `type` (lowercase) and `description`. `allowedValues` appears only on `category`. No `defaultValue` or `default` key appears on any entry.
4. With a missing or invalid token, the response is 401 `application/problem+json`. With a valid token that lacks `RULE_READ`, it is 403 `application/problem+json`. Both use the existing security handlers, with no new error handling.
5. Add a test class `src/test/java/com/monedasegura/decision/feature/FeatureControllerTests.java`. It follows the `MeControllerTests` pattern, gets its users and tokens from `rbac.TestAuth`, and covers the acceptance criteria below.
6. Do not change `FeatureCatalog`, `FeatureDefinition`, `FeatureType`, `FeatureService`, `SecurityConfiguration` or any migration.

## Acceptance criteria
1. A user with `RULE_READ` (created with `auth.createUser(RoleCode.ANALYST)`) calls `GET /api/v1/features` and gets 200 with a JSON array of exactly 20 entries. The `name` values, in order, are: `amount, amount_vs_avg_30d, spend_24h, tx_count_5m, tx_count_1h, same_amount_counterparty_10m, minutes_since_prev, km_from_home, km_from_prev, implied_speed_kmh, hour_of_day, is_night, category, is_new_device, device_age_days, customers_on_device, failed_logins_1h, password_changed_24h, account_age_days, score`. Verify with a test in `FeatureControllerTests`.
2. The `category` entry has `type` = `string` and `allowedValues` equal, in order, to `entertainment, food_dining, gas_transport, grocery_net, grocery_pos, health_fitness, home, kids_pets, misc_net, misc_pos, personal_care, shopping_net, shopping_pos, travel, unknown`. Verify with a test.
3. Every entry has non-empty `name`, `type` and `description`. Every `type` is one of `number, integer, boolean, string`. No entry other than `category` has an `allowedValues` key. No entry has a `defaultValue` or `default` key. `score` has `type` = `number`. Verify with a test.
4. A user created with no roles (`auth.createUser()`) gets 403 with content type `application/problem+json` and a body `status` of 403. Verify with a test.
5. A request with no `Authorization` header gets 401 with content type `application/problem+json` and a body `status` of 401. Verify with a test.
6. `grep -n "hasAuthority('RULE_READ')" src/main/java/com/monedasegura/decision/feature/*.java` finds the guard on the new controller method.
7. `git diff origin/develop --stat` shows no changes to `FeatureCatalog.java`, `FeatureDefinition.java`, `FeatureType.java`, `FeatureService.java`, `SecurityConfiguration.java` or `src/main/resources/db/migration/`.

## Out of scope
- Any change to `FeatureCatalog`, `FeatureDefinition`, `FeatureType`, `FeatureService` or feature computation.
- Caching, paging, filtering or query parameters on `/features`: the contract defines none.
- Adding a DTO or mapping layer: the existing record already matches the contract.
- Changes to the security configuration, the error handlers or `web.ApiExceptionHandler`.
- Rule-editor endpoints (`/rules`, rule versions) and the other contract operations.
- Edits to `monedasegura-infra` docs or any other repo.

## Assumptions
- The array is returned directly, not wrapped in `PageResponse`: the contract's 200 schema is a plain array.
- The tests use ANALYST as the `RULE_READ` user: any seeded role would do, and the issue doesn't name one.
- No doc update is needed: AGENTS.md doesn't list endpoints, and the contract and `features.md` already describe `/features`.
- The new controller returns `FeatureCatalog.all()` directly instead of injecting `FeatureService`: the catalog is static, and the issue rules out changes to `FeatureService`.
