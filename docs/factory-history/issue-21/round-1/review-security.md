VERDICT: PASS

## Summary
- Adds `POST /models/retrain`, a daily 02:00 cron and a one-shot startup bootstrap. All three go through `RetrainingService.run`, which trains via the scoring-service, registers a CANDIDATE and activates it only when the quality gate passes.
- The endpoint is guarded by `hasAuthority('MODEL_TRAIN')` (by permission, not by role). A test checks that an ANALYST gets 403.
- Training rows pass through `FeatureVector.of`, which accepts exactly the catalog features, so `scenario` and `source` never reach the scoring-service. `scenario` is only used to derive the seed label.
- Error details in the new 503/409 responses come from `ScoringModelClient`, which already strips exception messages and URLs. No secrets, tokens or personal data are logged or committed.
- No new dependencies and no SQL built from user input: the seed query is static with bound `limit`/`offset`.

## Findings
None.

## Notes
- `src/main/java/com/monedasegura/decision/model/RetrainingService.java:98` The one-run `ReentrantLock` only holds within one instance. With more than one decision-service replica, the cron and manual runs could overlap and race on `nextVersion()`. The scoring-service's 409 on an existing version limits the damage. A DB advisory lock or ShedLock would close this if the service is ever scaled out.
- `ModelController.retrain` holds a request thread for up to 120 s (the retrain timeout). Because the lock is held during that time, a holder of `MODEL_TRAIN` cannot pile up concurrent runs; extra requests get 409. This is acceptable for a privileged endpoint.
- `TrainingSetBuilder` loads every resolved case and the whole seed dataset into memory (unless `retraining.seed-limit` is set). This is an availability point, not a security one, and it is reachable only by `MODEL_TRAIN` holders and the scheduler.
- Scheduled and bootstrap runs record `trained_by = null`, which is the expected audit trail for a system run.
