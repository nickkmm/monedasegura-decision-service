ESCALATE

## Summary
- Adds `GET /api/v1/features` (`listFeatures`), which returns `FeatureCatalog.all()`: 19 features in `features.md` order, then `score`.
- The endpoint is guarded by `@PreAuthorize("hasAuthority('RULE_READ')")`, matching the contract's `x-required-permission`. 401 and 403 responses come from the existing problem+json handlers.
- The diff is two new files: `FeatureController` and `FeatureControllerTests`. No changes to the catalog, security config, migrations, env vars or dependencies.
- Round 1: `GATE: PASS` (57 tests, 0 failures). The code review and the security review both say `VERDICT: PASS`, with no findings.
- Escalated only because a person always merges in this project. The recommendation is to merge.

## Why
Every acceptance criterion is met and has test evidence. The final round passed with clean reviews, and the change stays inside intake's Scope. The change does not touch JWT handling, permission definitions, migrations, env vars, `docker-compose.yml` or CI. It matches `decision-api.yaml` (`/features`, `FeatureDefinition`) and `features.md`.

## Acceptance criteria
1. A RULE_READ user (ANALYST) gets 200 with 20 entries in the specified order: met. `listsTheCatalogInOrder` asserts the size and the exact order. I spot-checked the order in `FeatureCatalog.java` against `docs/features.md` lines 24-42, and it matches.
2. `category` is `string` with the 15 allowed values in order: met. `listsTheCategoryValues` checks this. I confirmed the `CATEGORIES` list in `FeatureCatalog.java` matches the issue.
3. Shape: every entry has a non-empty name, type and description, the types are valid, only `category` has `allowedValues`, no entry has `default` or `defaultValue`, and `score` is `number`. Met: `matchesTheFeatureDefinitionShape` checks this, and it agrees with the contract schema (required `name`, `type`, `description`, optional `allowedValues`).
4. A user with no roles gets 403 problem+json with `status` 403: met (`deniesAUserWithoutRuleRead`).
5. A request with no token gets 401 problem+json with `status` 401: met (`rejectsAMissingToken`).
6. The guard is on the controller method: met. I saw `@PreAuthorize("hasAuthority('RULE_READ')")` on `listFeatures` in the diff.
7. No changes to the catalog, records, `FeatureService`, `SecurityConfiguration` or migrations: met. `git diff origin/develop...HEAD --stat` shows only the two new files (151 insertions).

## For the human
Recommendation: merge

- No project-specific stop condition applies. The change matches the contract and `features.md`, and it has no migration, env var, `docker-compose.yml`, JWT or permission-model change. It uses the existing `RULE_READ` permission and does not alter it.
- To check quickly: confirm the controller returns `FeatureCatalog.all()` directly, which spec Assumption 4 allows, and confirm the 403 test uses a user with no roles. Every seeded role has `RULE_READ`, so a seeded role can't test the 403.
- Files:
  - `src/main/java/com/monedasegura/decision/feature/FeatureController.java`
  - `src/test/java/com/monedasegura/decision/feature/FeatureControllerTests.java`
