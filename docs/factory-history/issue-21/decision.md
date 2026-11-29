ESCALATE

## Summary
- Adds retraining in three ways: a daily 02:00 `America/Bogota` cron, `POST /models/retrain` (`MODEL_TRAIN`) and a one-time async bootstrap at startup. All three go through `RetrainingService.run`. That method takes a one-run lock, trains through the scoring-service `/retrain`, registers a CANDIDATE and applies the `model.md` §8 quality gate.
- `TrainingSetBuilder` builds one row per resolved case from its transaction's ORIGINAL decision features, plus the seed rows. Seed features are computed as of each transaction's own time and cached after the first build.
- Round 1: `GATE: PASS` (243 tests). The code review and the security review are both `VERDICT: PASS` with no findings.
- The change stays inside intake's Scope and matches the `/models/retrain` contract. There is no migration, no new dependency, and no change to docker-compose, CI or env vars.
- This is an escalation because every decision in this project needs a person to merge, and because a passing run automatically switches the model that scores live traffic.

## Why
All 14 spec criteria are met with test evidence, and I checked several myself. The final round is clean. None of the project's "don't merge yet" triggers apply: the code matches `decision-api.yaml` and `model.md` §8, and it adds no migration, env var, docker-compose change or JWT/permission-model change. The endpoint only uses the existing `MODEL_TRAIN` authority, as the contract says. The change does make automated writes to production data: it registers models and activates them on the live scoring path. So a person should merge it knowingly.

## Acceptance criteria
1. Training set: met. `TrainingSetBuilderTests` covers ORIGINAL versus REEVALUATION features, OPEN and IN_REVIEW cases being excluded, BALANCE_QUERY being excluded, point-in-time `tx_count_1h`, and exactly the 19 catalog keys. Every row goes through `FeatureVector.of`, and I checked that in `TrainingSetBuilder.build`.
2. Seed limit and cache: met. `stopsAtTheSeedLimit` and `reusesTheSeedRowsButReadsTheCasesAgain` cover them.
3. Bootstrap run: met. `theFirstRunPassesTheGateAndBecomesActive` checks v1, ACTIVE, one `PUT /active-model`, `randomSeed` 42, and no `scenario` or `source` in the body.
4. Worse PR-AUC: met. With `aWorsePrAucStaysCandidateAndKeepsTheActiveModel`, v2 stays CANDIDATE, v1 remains the only ACTIVE row, and the stored gate equals the response.
5. MIN_NEW_LABELS: met. 49 fails, 50 passes, and cases resolved before `trained_at` are not counted.
6. RECALL_NOT_WORSE: met. I spot-checked `recallMayDropByExactlyTwoPoints`: with active recall 0.55, 0.53 passes and 0.5299 fails. It uses the 1e-9 epsilon in `RetrainingService.qualityGate`.
7. Manual success: met. The response is 201 with `trigger: MANUAL`, `trainedBy.id` set to the caller, and `qualityGate`.
8. Run in progress: met. The second call gets 409 problem+json, and a call after the first run finishes gets 201 with v2.
9. Scoring down: met. The response is 503 problem+json and no row is inserted.
10. Scoring 409 or 422: met. The response is 409 and its detail carries the scoring detail.
11. No permission: met. I spot-checked `aUserWithoutModelTrainCannotRetrain`: ANALYST gets 403, no `/retrain` request is sent and no row is inserted. The endpoint uses `@PreAuthorize("hasAuthority('MODEL_TRAIN')")`.
12. Cron: met. A reflection test checks `cron = "0 0 2 * * *"` and `zone = "America/Bogota"`, and I confirmed both in `RetrainingScheduling`.
13. Background jobs off in tests: met. I confirmed in the diff that both flags are true in `src/main/resources/application.yml` and false in the test config. A test also checks that neither bean exists in the test context.
14. AGENTS.md: met. The Models and Endpoints bullets are updated.

## For the human
Recommendation: merge

No blocking issue was found. Before merging, please decide or check these points:
- **Automatic activation in production.** With `retraining.schedule-enabled` and `retraining.bootstrap-enabled` both `true` by default, a fresh stack trains and activates v1 by itself. After that, any nightly run that passes the gate replaces the live model. Confirm that this is what you want for the demo environment.
- **Bootstrap time on the real seed.** The seed is about 70k transactions (`data.md` §1), and `TrainingSetBuilder` calls `FeatureService.compute` once for each of them. The tests only use a few rows. Run the bootstrap once against the full stack and confirm that the feature build and the 120 s `/retrain` timeout hold up. If the bootstrap has not filled the seed cache yet, the first manual call computes it inside the HTTP request.
- **Known limits from the reviews, none blocking.** The lock works only inside one instance; that is fine for one replica, and the scoring 409 limits the damage if two instances race. `RetrainingService.number()` would throw an NPE if an ACTIVE row lacked `prAuc` or `recall` in `metrics_json`, but rows created by this flow always have them.

Files to look at:
- `src/main/java/com/monedasegura/decision/model/RetrainingService.java`
- `src/main/java/com/monedasegura/decision/model/TrainingSetBuilder.java`
- `src/main/java/com/monedasegura/decision/model/RetrainingBootstrap.java`
- `src/main/java/com/monedasegura/decision/model/RetrainingScheduling.java`
- `src/main/java/com/monedasegura/decision/cases/FraudCaseRepository.java`
- `src/main/resources/application.yml`
