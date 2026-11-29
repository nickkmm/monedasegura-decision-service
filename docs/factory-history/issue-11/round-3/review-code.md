VERDICT: PASS

## Summary
- Adds the rule engine in `rule`: condition model, validator, evaluator, `Severity`, `ActiveRuleSource` and the cached `ActiveRuleCache`.
- The code matches the spec: the validator reports every error with the required paths, the evaluator emits one hit per version and ignores SHADOW hits in the verdict, and null values never match.
- The cache is thread-safe: it uses a volatile snapshot with synchronized reload and invalidate, and a lazy 30 s refresh.
- Tests cover every acceptance criterion, and the AGENTS.md bullet is present. There is no migration change and no controller.
- Round-3 checks pass (103 tests, BUILD SUCCESS).

## Findings
None.

## Notes
- No earlier review file exists, so this is a first full review of commits a6035db and 49c99a8.
- `ActiveRuleCache.rules()` reads `snapshot` and then calls `reload()`. A concurrent `invalidate()` between those two steps is handled, because `reload()` re-checks the snapshot under the lock.
