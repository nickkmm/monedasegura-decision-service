# Feedback 1

From @nickkmm after the job escalated.

CI fails on PR #36: ModelSyncTests.whenEnabledTheSyncRunsAtStartup fails consistently in GitHub Actions (expected: "UP" but was: null; log shows "The scoring-service health check failed: The scoring-service is unreachable (ResourceAccessException)"). It passed locally and on the earlier CI run, so it depends on timing. Make the test deterministic: make sure the stub server is ready before the context starts and wait (e.g. Awaitility or a bounded poll) for the startup sync to finish before asserting the health status. Do not weaken the assertion. CI run: https://github.com/nickkmm/monedasegura-decision-service/actions/runs/46232681232
