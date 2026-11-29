DECISION: ACCEPT
RISK: medium
SURFACES: none
RESCOPED: no

## Summary
- Accepted as written: a pure rule engine in the `rule` package that validates conditions, evaluates every ACTIVE and SHADOW version, and computes the verdict from `docs/model.md` §5.
- The dependency is in place: `FeatureCatalog`, `FeatureVector` and the rule entities (`RuleVersion`, `RuleStatus`, `RuleAction`) are on `develop`, and V2 seeds the initial rules.
- No HTTP endpoint and no schema change, so the shared docs don't need to change first.
- Risk is medium because every future decision depends on this verdict logic and the cache.

## Scope
Build, in package `rule`:
- `ConditionSet` / `Condition {feature, op, value}`, parsed from `rule_version.condition_json` (`{"all":[...]}`, all conditions must hold).
- `ConditionValidator`: `all` must not be empty. `feature` must be in `FeatureCatalog` (which includes `score`). Allowed operators depend on the feature type:
  - number, integer and `score`: `> >= < <= = != in`, with numeric values.
  - boolean: `= !=`, with a boolean value.
  - string: `= != in`, with string values. For `category`, only the catalog's allowed values.
  
  The validator returns field-level errors with paths such as `condition.all[0].op`, ready for a later 400 response.
- `RuleEvaluator.evaluate(FeatureVector, Double score)` returns `Evaluation {verdict, hits}`:
  - Each ACTIVE and SHADOW version gives exactly one `RuleHitResult {ruleVersionId, ruleId, ruleCode, version, action, matched, shadow}`, whether it matched or not.
  - A condition on `score` never matches when the score is null.
  - The verdict is the most severe matched ACTIVE action (`BLOCK` > `REVIEW`), or `APPROVE` if nothing matched. SHADOW hits never count.
  - Numbers compare as doubles (5 = 5.0). `in` matches any element.
- `ActiveRuleCache`: loads ACTIVE and SHADOW versions with their rule codes from the database. `invalidate()` makes the next call reload, and the cache also refreshes at least every 30 s.
- `Severity` helper that orders `Verdict` / `RuleAction`.
- Tests for acceptance criteria 1 to 5 of the issue. The cache test uses Testcontainers. The rest are unit tests.

Left out, as the issue says: rule CRUD endpoints, lifecycle transitions, backtests, shadow statistics and persisting hits.

## Why
The issue is specific, matches `docs/model.md` §2, §5 and §6, and builds on code already on `develop`: `feature/FeatureCatalog.java` (types, `category` values, `score`), `feature/FeatureVector.java`, the `rule` entities and repositories, and the seed rules in `V2__seed_rbac_and_rules.sql`. It adds a self-contained module with no endpoint and no migration, so it fits in one pull request.
