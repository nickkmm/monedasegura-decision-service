ESCALATE

## Summary
- Adds the rule engine in package `rule`: condition model, `ConditionValidator`, `RuleEvaluator`, `Severity`, and `ActiveRuleCache`, which reloads after `invalidate()` and when its snapshot is older than 30 s.
- The verdict logic follows `docs/model.md` §5: every ACTIVE and SHADOW version gets one hit, SHADOW hits don't count, and a null score never matches.
- Round 3 gate PASS with 103 tests and BUILD SUCCESS. The one code review is PASS with no findings. The round 1 and 2 failures were a Windows/OneDrive file lock on the jar after all tests had passed, not a code problem.
- The change stays in scope: no migration, no endpoint, no env var, no compose or CI change, no new dependency.
- ESCALATE only because a person always merges in this project. Recommendation: merge.

## Why
Every acceptance criterion is met. I checked the main code and the seed-rule tests myself, and they match V2's seed and model.md §5. Nothing in the diff touches auth, JWT, permissions, the schema, deploy config or the shared contracts. The only repository change is a new read-only JPQL query (`findWithRuleByStatusIn`, with a fetch join on the rule).

## Acceptance criteria
1. Seed scenarios (0.95 gives BLOCK, 0.7 gives REVIEW, 0.2 with tx_count_1h 6 gives BLOCK, null score with amount 3.5M and a new device gives REVIEW with SCORE_* hits matched=false, five hits each): met. I spot-checked `RuleEvaluatorTests` and `RuleFixtures`: the fixture conditions and actions match `V2__seed_rbac_and_rules.sql` lines 81-85, and each case asserts `hasSize(5)`. They pass in the round-3 log (34 tests).
2. SHADOW BLOCK hit recorded but not counted: met. `shadowHitIsRecordedButDoesNotCount` covers it, and `RuleEvaluator.evaluate` only raises the verdict when `matched && !shadow`.
3. Parameterized test for every operator: met per build.md (`evaluatesEachOperator`, 26 cases, including `in` on category, `!=` on a boolean, 5 vs 5.0 and numeric `in`). Number comparison in `RuleEvaluator.same/compare` uses `doubleValue()`.
4. `ConditionValidatorTests` paths: met. All five rejection cases have the required paths and the seed conditions validate cleanly. 12 tests pass.
5. `ActiveRuleCacheTests` (Testcontainers): met. After `invalidate()`, the new ACTIVE and SHADOW versions are seen, and DRAFT and RETIRED versions are not loaded. 2 tests pass.
6. Severity ordering test: met (`SeverityTests`, 3 tests).
7. AGENTS.md bullet: met. The "Rules" bullet is in the "This repo" section.
8. No migration change and no `@RestController`: met. The diffstat shows only `rule/` sources and tests, `RuleVersionRepository` and `AGENTS.md`.

## For the human
Recommendation: merge

- None of this project's stop conditions apply. There is no change to `monedasegura-infra/docs` contracts, the data model or the feature catalog, no migration, env var or `docker-compose.yml` change, and nothing touches JWT, permissions, the scoring token or the simulator's access rule.
- The one judgment to confirm is in the spec's Assumptions. A condition on a feature whose value is null never matches, the same rule model.md §5 sets for a null score. `INTEGER` features also accept decimal thresholds. Both look like sensible engineering choices, not product decisions.
- Files to look at: `src/main/java/com/monedasegura/decision/rule/RuleEvaluator.java` (verdict and operators), `ActiveRuleCache.java` (thread safety and the 30 s refresh), `ConditionValidator.java`, and `RuleVersionRepository.java` (new query).
- Environment, not this PR: two gate rounds failed because OneDrive locked `target/*.jar` in the worktree during `spring-boot:repackage`. Consider excluding `.worktrees/` or `target/` from OneDrive sync, or moving the checkout out of OneDrive.
