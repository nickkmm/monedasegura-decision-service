ESCALATE

## Summary
- Round 2 fixes the CI flake you reported in `ModelSyncTests.whenEnabledTheSyncRunsAtStartup`. It changes only test code, in one commit (`f76b7d7`).
- The test now waits for the stub to answer before the context starts. It then polls until `ScoringHealth` has stored a snapshot and asserts `UP`. The assertion is just as strict as before.
- Gate passed on `f76b7d7` (150 tests, 0 failures). Both round 2 reviews say PASS with no findings. Production code is the same as in round 1: the registry list, manual activation, `ScoringModelClient` and `ModelSync`.
- I'm escalating because a project rule requires it: the change adds a second client that sends the scoring token and two permission-gated endpoints, one of which changes the live scoring model.

## Why
The work is complete, tested and inside intake's Scope, and I found no defect. The round 2 fix is right: CI got `null`, not `UNREACHABLE`, which means the old test asserted before `sync()` had stored its result. The new poll waits for exactly that. This project's rules still say a person must check changes that touch the scoring token or permissions before they merge.

## Acceptance criteria
1. Registry list: met. `ModelRegistryTests.listsEveryVersionNewestFirstInTheContractShape` and `anAuditorCanListButAUserWithoutModelReadCannot` cover the v3, v2, v1 order, metrics, `qualityGate`, `trainedBy` as null vs. a `UserRef`, AUDITOR 200 and no-role 403.
2. Activation succeeds: met. `activatingTheCandidateLoadsItAndRetiresThePreviousActive` checks for exactly one PUT with body `{version, artifactUri, sha256}` and the token header, then v3 ACTIVE, v2 RETIRED and an ACTIVE count of 1.
3. Activation rejected: met. I checked this myself in `ModelActivationService.activate`: `find` and `requireCandidate` run before `setActiveModel`, so a 404 or 409 never calls the scoring-service. The controller gates the endpoint with `hasAuthority('MODEL_TRAIN')`. The tests cover ANALYST 403, ACTIVE and RETIRED 409, and unknown id 404, all with no PUT.
4. Scoring failure: met. I checked this myself: a `Failed` outcome throws `ConflictException` with the scoring detail before the `TransactionTemplate` runs, so the database is untouched. `aScoringFailureChangesNothing` confirms this.
5. Model sync: met. `ModelSyncTests` covers one PUT for DEGRADED/null, no further PUT for UP/v2, and UNREACHABLE with no exception when the stub is stopped.
6. Scheduling: met. The default test context has no `ModelSyncScheduling` bean. The enabled context stores an `UP` snapshot from its startup sync within 5 s and never calls `sync()`. This test is now deterministic (round 2).
7. `setActiveModel` mapping: met. `ScoringModelClientTests` maps 200, 404, 422, 500, 502 and timeout. It also checks a null `activeModel` and that the token does not appear in the output.
8. `retrain` mapping: met. `ScoringModelClientTests` maps 201, 409, 422, 503 and timeout, and checks the request body shape.
9. Config and docs: met. `scoring.model-sync.enabled` is `true` in the main `application.yml` and `false` in the test config, and AGENTS.md has the **Models** bullet.

## For the human
Recommendation: merge (after you've checked the points below)

The round 2 fix does what feedback 1 asked, and I found no defect. Under this project's rules, a person must check the following before merging:

1. **CI.** Confirm that the GitHub Actions run on PR #36 at `f76b7d7` is green. The gate passed locally, but the flake only appeared in CI. Test changes: `src/test/java/com/monedasegura/decision/model/ModelSyncTests.java` and `src/test/java/com/monedasegura/decision/scoring/ScoringStub.java` (`awaitReady`).
2. **Scoring token.** `src/main/java/com/monedasegura/decision/scoring/ScoringModelClient.java` sends `ScoringProperties.token()` as `X-Service-Token` on `/health`, `/active-model` and `/retrain`, the same way `ScoringClient` does. Logs and failure details include only the exception type. Confirm these calls should carry the same service token.
3. **Permissions.** `src/main/java/com/monedasegura/decision/model/ModelController.java` gates the list with `MODEL_READ` and activation with `MODEL_TRAIN`, matching the contract. Only DATA_SCIENTIST has `MODEL_TRAIN` in the seed.
4. **Risks the spec accepted** (both in `src/main/java/com/monedasegura/decision/model/ModelActivationService.java`):
   - Nothing locks against two activations at the same time, and no unique index enforces a single ACTIVE row. If that happens, `ModelSync` uses the newest ACTIVE row.
   - The scoring-service's problem `detail` is passed back to the caller in the 409.
5. **Sync is on by default.** `src/main/resources/application.yml` turns on `ModelSync`, which runs at startup and every 30 s and pushes the database's ACTIVE version to the scoring-service.
