VERDICT: PASS

## Summary
- Adds `GET /api/v1/features` (`FeatureController.listFeatures`) that returns `FeatureCatalog.all()` unchanged, guarded by `@PreAuthorize("hasAuthority('RULE_READ')")`.
- The two-file diff matches the spec: no changes to the catalog, `FeatureDefinition`, `FeatureType`, `FeatureService`, security config or migrations.
- The endpoint path, operation, permission and 200/401/403 responses match `decision-api.yaml` (`listFeatures`, `FeatureDefinition`).
- `FeatureControllerTests` covers the five test-based acceptance criteria (order, category values, shape, 403, 401) following the `MeControllerTests` pattern with `rbac.TestAuth`.
- Checks passed on this commit (57 tests, 0 failures), and I found no bugs, weakened tests or convention breaks.

## Findings
None.

## Notes
- The controller returns the static catalog directly and skips `FeatureService`. The spec allows this and rules out changes to `FeatureService`, so this is fine.
- The commit message is one imperative line and the diff holds only the two new files. The `Co-Authored-By` trailer is the builder's and is not a finding.
