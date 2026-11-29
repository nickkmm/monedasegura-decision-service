DECISION: ACCEPT
RISK: low
SURFACES: security
RESCOPED: no

## Summary
- Accepted as written: a read-only `GET /features` endpoint that serves the existing `FeatureCatalog.all()`.
- The catalog, `FeatureDefinition` (with `defaultValue` already `@JsonIgnore`d) and the lowercase `FeatureType` values are in place from #9, so the only new code is a controller and its tests.
- The JWT and permission security from #8 is merged on `develop`, so nothing blocks this.
- Rated low risk. The `security` surface is ticked because the endpoint has a permission guard.

## Scope
Build:
- `GET /api/v1/features` (operation `listFeatures`), guarded by `@PreAuthorize("hasAuthority('RULE_READ')")`.
- It returns 200 with a JSON array of the 20 `FeatureDefinition` entries from `FeatureCatalog.all()`: the 19 features in `docs/features.md` order, then `score`.
- Each entry has `name`, `type` (`number | integer | boolean | string`) and `description`. `allowedValues` appears only on `category`, with the 15 values in the issue's order, ending in `unknown`. No default-value field is ever sent.
- Missing or invalid token: 401 `application/problem+json`. Valid token without `RULE_READ`: 403 `application/problem+json`. Both go through the existing security and `web.ApiExceptionHandler` handling.
- Tests use `rbac.TestAuth` and cover:
  - a 200 for a user with `RULE_READ` (e.g. ANALYST), checking the count, the order, `score` last, the `category` values, and that no default field appears;
  - a 403 for a user with no roles;
  - a 401 with no token.

Left out (as the issue says): any change to `FeatureCatalog`, `FeatureDefinition` or `FeatureService`.

## Why
The contract (`decision-api.yaml`, `/features` and `FeatureDefinition`) is already defined. The code in `feature/FeatureCatalog.java`, `feature/FeatureDefinition.java` and `feature/FeatureType.java` already produces exactly that shape, so this is a small controller-only PR. One note for the tests: every seeded role, ADMIN included, has `RULE_READ` (`V2__seed_rbac_and_rules.sql`), so the 403 case needs a user created with no roles.

## Questions
