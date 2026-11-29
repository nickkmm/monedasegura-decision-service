VERDICT: PASS

## Summary
- Adds a single read-only endpoint, `GET /api/v1/features`, which returns the static `FeatureCatalog.all()` list.
- The endpoint is guarded by `@PreAuthorize("hasAuthority('RULE_READ')")`, which matches the contract's `x-required-permission`. It checks a permission, not a role.
- It takes no input, so there is no injection or XSS surface. It returns no personal data, ids or secrets.
- The 401 and 403 paths use the existing problem+json security handlers, and both are tested.
- No dependency, config, migration or secret changes.

## Findings
None.

## Notes
- The response is static catalog metadata: feature names, types, descriptions and category values. `defaultValue` stays `@JsonIgnore`, so no internal defaults are exposed.
- The endpoint is authenticated and has no side effects, so its lack of a rate limit is not a concern.
- The tests contain no hardcoded tokens or credentials. Users and tokens come from `rbac.TestAuth`.
