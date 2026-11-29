STATUS: READY

# Build: Serve the feature catalog at GET /features

## Summary
- New `GET /api/v1/features` (`listFeatures`) returns `FeatureCatalog.all()`: 20 entries, the 19 features in `features.md` order, then `score`.
- It is guarded by `@PreAuthorize("hasAuthority('RULE_READ')")`. 401 and 403 come from the existing problem+json handlers.
- `FeatureControllerTests` covers all five test-based acceptance criteria.
- The catalog, the records, the security config and the migrations are unchanged. Draft PR #31.

## Changes
- `src/main/java/com/monedasegura/decision/feature/FeatureController.java` (new): a `@RestController` with `@GetMapping("/features")` that returns `FeatureCatalog.all()` unchanged, guarded by `hasAuthority('RULE_READ')`.
- `src/test/java/com/monedasegura/decision/feature/FeatureControllerTests.java` (new): MockMvc tests in the `MeControllerTests` pattern. Users and tokens come from `rbac.TestAuth`.

## Acceptance criteria
1. [x] An ANALYST gets 200 with exactly 20 entries whose names are in the specified order: `listsTheCatalogInOrder` passes. It asserts status 200, a JSON content type, size 20 and `containsExactlyElementsOf` the 20 names.
2. [x] `category` has `type` = `string` and the 15 `allowedValues` in order: `listsTheCategoryValues` passes.
3. [x] Every entry has a non-empty name, type and description. Every type is in {number, integer, boolean, string}. Only `category` has `allowedValues`. No entry has `defaultValue` or `default`. `score` is `number`: `matchesTheFeatureDefinitionShape` passes.
4. [x] A user with no roles gets 403 `application/problem+json` with body `status` 403: `deniesAUserWithoutRuleRead` passes.
5. [x] A request with no `Authorization` header gets 401 `application/problem+json` with body `status` 401: `rejectsAMissingToken` passes.
6. [x] `grep -n "hasAuthority('RULE_READ')" src/main/java/com/monedasegura/decision/feature/*.java` prints `FeatureController.java:12:	@PreAuthorize("hasAuthority('RULE_READ')")`.
7. [x] `git diff origin/develop --stat` lists only `FeatureController.java` and `FeatureControllerTests.java` (2 files, 151 insertions).

## Validation
- `bash factory/checks.sh` (run from the worktree): passed. BUILD SUCCESS, 57 tests with 0 failures, including `FeatureControllerTests` (5 tests run, 0 failures).
- `git diff origin/develop --stat`: only the two new files.
- `git status --porcelain`: empty.

## Log
### Round 1
- Checked that the branch is `factory/006-serve-the-feature-catalog`.
- Added `FeatureController` and `FeatureControllerTests`, following `AuthController` and `MeControllerTests`.
- Ran the checks (passed), committed, pushed, and opened draft PR #31 against `develop`.
- No dev-server or browser check: the endpoint has no UI, and MockMvc tests cover every criterion.
