VERDICT: PASS

## Summary
- Adds the feature package: FeatureService, catalog (19 + score), FeatureVector, RecentActivitySource with a Postgres implementation, and ProfileFeatures.
- All values come from indexed SQL aggregates through JdbcClient; windows are [at-w, at), exclusion id and future rows are handled.
- FeatureService depends only on RecentActivitySource; PostgresRecentActivitySource appears only in its own file.
- No migration, no entity-list loading. Tests cover history, defaults, travel/night, exclusions, catalog and serialization.
- Checks passed; no blocking issues found.

## Findings
None.

## Notes
- Unknown customer throws IllegalArgumentException, matching the spec.
