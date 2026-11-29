ESCALATE

## Summary
- Round 3 merges `origin/develop` (PR #37, `POST /transactions`) into the branch as feedback 2 asked, in merge commit `2c97758`. There was no rebase and no force-push.
- The one conflict, in `ModelVersionRepository.java`, keeps the methods from both sides: this branch's three finders and develop's `findFirstByVersion`.
- The gate passed on `2c97758` with 167 tests and 0 failures, covering the tests from both PRs. The code and security reviews both say PASS with no findings.
- Production code is the same as in rounds 1 and 2: the registry list, manual activation, `ScoringModelClient` and `ModelSync`.
- I'm escalating because a project rule requires it. The change adds a second client that sends the scoring token, plus two permission-gated endpoints, and one of them changes the live scoring model.

## Why
The merge does what feedback 2 asked. I read the resolved `ModelVersionRepository` and it is a clean union of both sides. Every acceptance criterion is met, the change stays inside intake's Scope, and it adds no migration, dependency, new environment variable, CI change or `docker-compose.yml` change. Still, this project's rules say a person must check changes that touch the scoring token or permissions before they merge.

## Acceptance criteria
1. Registry list: met. `ModelRegistryTests.listsEveryVersionNewestFirstInTheContractShape` and `anAuditorCanListButAUserWithoutModelReadCannot` cover:
   - the order v3, v2, v1
   - metrics, `featureImportance` and `qualityGate`
   - `trainedBy` as a `UserRef` or null
   - AUDITOR gets 200 and a user with no roles gets 403
2. Activation succeeds: met. `activatingTheCandidateLoadsItAndRetiresThePreviousActive` checks for exactly one PUT with body `{version, artifactUri, sha256}` and the token header. Afterwards v3 is ACTIVE, v2 is RETIRED and the ACTIVE count is 1.
3. Activation rejected: met. I checked this myself in `ModelActivationService.activate`. `find` and `requireCandidate` run before `setActiveModel`, so a 404 or 409 never calls the scoring-service. The tests cover ANALYST 403, ACTIVE and RETIRED 409, and unknown id 404, all with no PUT.
4. Scoring failure: met. I checked this myself. A `Failed` outcome throws `ConflictException` with the scoring detail before the `TransactionTemplate` runs, so the database is not touched. `aScoringFailureChangesNothing` confirms it.
5. Model sync: met. `ModelSyncTests` covers:
   - one PUT for DEGRADED with a null `activeModel`
   - no further PUT once the stub reports UP/v2
   - UNREACHABLE with no exception when the stub is stopped
6. Scheduling: met. The default test context has no `ModelSyncScheduling` bean. With sync enabled, the startup sync stores an `UP` snapshot within 5 s without calling `sync()`. Round 2 made this test deterministic.
7. `setActiveModel` mapping: met. `ScoringModelClientTests` maps 200, 404, 422, 500, 502 and timeout. It also checks a null `activeModel` and that the token never appears in the output.
8. `retrain` mapping: met. `ScoringModelClientTests` maps 201, 409, 422, 503 and timeout, and checks the shape of the request body.
9. Config and docs: met. `scoring.model-sync.enabled` is `true` in `src/main/resources/application.yml` and `false` in the test config, and AGENTS.md has both the **Models** and **Decisions** bullets after the merge.

## For the human
Recommendation: merge, after you check the points below.

I found no defect. Under this project's rules, a person must check these before merging:

1. **CI on the merge commit.** Confirm that GitHub Actions is green for PR #36 at `2c97758`. The first local gate run in round 3 failed only because a Postgres Testcontainer timed out at startup, and the rerun passed with no code change. The `ModelSyncTests` flake from round 1 also only showed up in CI.
2. **Merge resolution.** `src/main/java/com/monedasegura/decision/model/ModelVersionRepository.java` should keep the methods from both sides, and `DecisionPipeline` (from #37) still uses `findFirstByVersion`.
3. **Scoring token.** `src/main/java/com/monedasegura/decision/scoring/ScoringModelClient.java` sends `ScoringProperties.token()` as `X-Service-Token` on `/health`, `/active-model` and `/retrain`, the same way `ScoringClient` does. Failure details and logs carry only the exception type. Confirm these calls should use the same service token.
4. **Permissions.** `src/main/java/com/monedasegura/decision/model/ModelController.java` gates the list with `MODEL_READ` and activation with `MODEL_TRAIN`, as the contract says. In the seed, only DATA_SCIENTIST has `MODEL_TRAIN`.
5. **Risks the spec accepted** (in `src/main/java/com/monedasegura/decision/model/ModelActivationService.java`):
   - Nothing locks against two activations at the same time, and no unique index enforces a single ACTIVE row. If that happens, `ModelSync` uses the newest ACTIVE row.
   - The 409 response passes the scoring-service's problem `detail` back to the caller.
   - Activations are not audited yet.
6. **Sync is on by default.** `src/main/resources/application.yml` turns on `ModelSync`. It runs at startup and every 30 s and pushes the database's ACTIVE version to the scoring-service.
