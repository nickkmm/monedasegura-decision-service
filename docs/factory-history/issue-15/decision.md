ESCALATE

## Summary
- Adds `GET /models` (`MODEL_READ`), `POST /models/{modelId}/activate` (`MODEL_TRAIN`), a `ScoringModelClient` for `/health`, `PUT /active-model` and `/retrain`, a `ScoringHealth` snapshot, and a `ModelSync` that runs every 30 s.
- All 9 spec criteria have tests. Gate passed (150 tests, 0 failures), and the code and security reviews both say PASS with no findings.
- The change matches the `ModelVersion` contract and `model.md`. It adds no migration, no new environment variable and no dependency, and it stays inside intake's Scope.
- I'm escalating because a project rule requires it: the change adds new code that sends the scoring token (`X-Service-Token`) and new permission-gated endpoints that change which model scores production traffic.

## Why
The work is complete, tested and inside scope, and I found no defect. This project's rules say a person must check any change that touches the scoring token or permissions before it merges. This one adds a second client that sends `SCORING_SERVICE_TOKEN`, plus two `@PreAuthorize` endpoints. One of those endpoints changes the live scoring model.

## Acceptance criteria
1. Registry list: met. `ModelRegistryTests.listsEveryVersionNewestFirstInTheContractShape` and `anAuditorCanListButAUserWithoutModelReadCannot` cover the v3/v2/v1 order, metrics, `featureImportance`, `qualityGate`, `trainedBy` null vs. `UserRef`, AUDITOR 200 and no-role 403.
2. Activation succeeds: met. `activatingTheCandidateLoadsItAndRetiresThePreviousActive` checks one PUT with exactly `{version, artifactUri, sha256}` plus the token header, v3 ACTIVE, v2 RETIRED and an ACTIVE count of 1.
3. Activation rejected: met. I checked this one myself: `aUserWithoutModelTrainCannotActivate` gives an ANALYST 403 with no PUT; `onlyACandidateCanBeActivated` gives 409 for the ACTIVE and RETIRED rows with no PUT; `anUnknownVersionIsNotFound` gives 404 problem+json. The service runs `requireCandidate` before it calls the scoring-service.
4. Scoring failure: met. I checked this one myself: in `aScoringFailureChangesNothing` a 422 "sha256 mismatch" returns 409 with that detail, v3 stays CANDIDATE, v2 stays ACTIVE and the ACTIVE count is 1. The code throws before the `TransactionTemplate` runs.
5. Model sync: met. `ModelSyncTests` checks that health null/DEGRADED leads to one PUT with v2, that UP/v2 adds no further PUT, and that an unreachable service gives `UNREACHABLE` with no throw.
6. Scheduling: met. The default test context has no `ModelSyncScheduling` bean. An `ApplicationContextRunner` with sync enabled receives `GET /health` at startup.
7. `setActiveModel` mapping: met. `ScoringModelClientTests` maps 200 to Loaded, 404 to NOT_FOUND, 422 to SHA_MISMATCH, 500 to ERROR and a slow response to TIMEOUT. It also checks that a null `activeModel` comes back as null and that the token is not in the output.
8. `retrain` mapping: met. `ScoringModelClientTests` maps 201 to Trained (with `version`, `sha256`, `prAuc`, `featureImportance`), 409 to VersionExists, 422 to Rejected and 503 to Unavailable, and checks the request body shape.
9. Config and docs: met. `scoring.model-sync.enabled` is `true` in main `application.yml` and `false` in the test config, and AGENTS.md has the **Models** bullet.

## For the human
Recommendation: don't merge yet

The change looks correct, tested and inside scope, and I found no defect. Under this project's rules it must not merge until a person has checked the scoring-token handling and the permission gates. Once you have checked the points below, it is ready to merge:

1. **Scoring token.** `src/main/java/com/monedasegura/decision/scoring/ScoringModelClient.java` (line 136) sends `ScoringProperties.token()` as `X-Service-Token`, the same way `ScoringClient` does. Logs and failure details carry only the exception type, never the token or a URL. Check that this new client's calls (`/health`, `/active-model`, `/retrain`) should carry the same service token.
2. **Permissions.** `src/main/java/com/monedasegura/decision/model/ModelController.java` gates the list with `hasAuthority('MODEL_READ')` and activation with `hasAuthority('MODEL_TRAIN')`, as the contract's `x-required-permission` says. Only DATA_SCIENTIST holds `MODEL_TRAIN` in the seed, and activating a version changes the model that scores live traffic.
3. **Risks the spec accepted, for you to confirm** (both in `src/main/java/com/monedasegura/decision/model/ModelActivationService.java`):
   - Nothing locks against two activations at the same time, and no unique partial index enforces a single ACTIVE row. Two simultaneous activations could leave two ACTIVE rows; `ModelSync` would then use the newest one.
   - The scoring-service's error detail is passed back to the caller in the 409. Keep internal paths and bucket names out of the scoring-service's problem details.
4. **Sync is on by default.** `ModelSync` (`src/main/java/com/monedasegura/decision/model/ModelSync.java`, `ModelSyncScheduling.java`) runs at startup and every 30 s in the real stack (`src/main/resources/application.yml`). It pushes the database's ACTIVE version to the scoring-service whenever `/health` reports a different one.

The security review also suggests recording activations in an audit log once auditing exists. That is not needed for this PR.
