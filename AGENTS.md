# AGENTS.md — monedasegura-decision-service

Instructions for any coding agent (Claude Code, Antigravity, others) working in this repo.

## What this repo is
The **decision-service** of MonedaSegura (Spring Boot 4.1, Java 21): the core of the system. It receives transactions, computes features, evaluates rules, asks the scoring-service for a score behind a circuit breaker, decides `APPROVE | REVIEW | BLOCK`, manages fraud cases, rules, model registry, users and RBAC, publishes decisions to Kafka, re-evaluates degraded decisions and runs the daily retraining job.

Owner: Nicolás. Status: **skeleton** — business code starts once the data model (ERD) is approved.

## Read first (shared context)
The shared specification lives in the sibling repo `../monedasegura-infra/docs/`. Read it; never copy it here.

| File | Why |
|---|---|
| `CONTEXT.md`, `MVP_PLAN.md` | the challenge and the MVP scope |
| `api/decision-api.yaml` | **the contract this service implements** (base path `/api/v1`) |
| `api/scoring-api.yaml` | the contract of the service this one calls |
| `model.md` | the database schema this service owns, the verdict algorithm (§5), rule lifecycle (§6), cases (§7), retraining (§8) |
| `features.md` | the exact feature names and definitions to compute |
| `architecture.md` | where this service sits in both flows |

If the code and those documents disagree, the documents win: change them first with a PR against `monedasegura-infra`, then the code.

**If `../monedasegura-infra` does not exist, stop and set up the workspace before doing anything else** — never guess a contract, a feature name or a table:

```bash
# from the folder that contains this repo
git clone https://github.com/nickkmm/monedasegura-infra.git
sh monedasegura-infra/scripts/bootstrap-workspace.sh
```

The repos are not linked through git; they only rely on being sibling folders inside one workspace folder (e.g. `SecureMoney/`).

## Language policy
- **Everything is in English**: code, identifiers, comments, logs, error messages, docs, commit messages, PR titles and descriptions.
- The only Spanish in the system is user-facing text in the Flutter app; this service returns English codes and enums, and the app translates them.

## Rules for this repo
- Implement the contract exactly: paths, status codes, field names (camelCase JSON) and RFC 9457 errors (`application/problem+json`).
- Authorization is **by permission, never by role**: `@PreAuthorize("hasAuthority('RULE_APPROVE')")`, using the permission listed in the operation's `x-required-permission`.
- Two-step approval: an approver can never approve their own rule version (`approved_by_id <> created_by_id`).
- This service owns the schema: every table change is a versioned migration that matches `docs/model.md`.
- Flyway migrations live in `src/main/resources/db/migration`. A merged `V<n>` is never edited: new changes go in the next `V<n>`.
- `scenario` and `source` are never features and are never sent to the scoring-service.
- The critical path (`POST /transactions`) must stay under 500 ms: no Kafka publishing, retraining or other slow work before the response. Scoring calls go through the circuit breaker with a short timeout; on failure decide with rules only and set `degraded = true`.
- Postgres is the source of truth; Redis is a rebuildable cache. If Redis fails, recompute features from Postgres.
- Secrets only from environment variables (`JWT_SECRET`, `SCORING_SERVICE_TOKEN`, datasource); never in code or committed config.
- Do not modify the other repos from here.

## Commands
```bash
./mvnw verify                       # compile + tests (needs JDK 21+ and a running Docker for Testcontainers)
./mvnw spring-boot:run              # run locally on :8080, base path /api/v1
docker build -t monedasegura/decision-service:dev .
```
The full stack (Postgres, Redis, Kafka, the other services) runs from `../monedasegura-infra` with `docker compose --profile apps up -d --build`.

## Branches and commits
- Never push to `develop` or `main`. Create `feature/<task>`, `fix/<task>` or `docs/<task>` and open a PR against `develop`.
- `develop → main` is opened and merged only by Nicolás.
- CI (`.github/workflows/ci.yml`) must pass before merging.
- One topic per PR; commit messages in English, imperative mood.

## Skills
Repo-specific skills go in `.agents/skills/<name>/SKILL.md` (`.claude/skills` is a symlink to it), so they stay versioned with the code.

<!-- factory:start (managed by monedasegura-infra factory/bin/install; edit it there) -->
## Software factory

`/factory run` builds every open GitHub issue labeled `factory` **and assigned to you** through intake → spec → build → gate → review → approve, one PR per issue. A person always reviews and merges the PR: the factory never merges. State is in `factory/jobs/` (gitignored, local to your machine); `factory/bin/job` is its only writer. Checks: `factory/checks.sh`. Dashboard: `cd factory && python3 -m http.server`, then open http://localhost:8000/dashboard.html.

| Command | What it does |
|---|---|
| `/factory run` | release the issues whose dependencies are merged, then build your queue (3 at a time) |
| `/factory run <n>` | build issue `<n>` now (it must be assigned to you) |
| `/factory divide <#n, file or text>` | split a large request into PR-sized issues, each with an owner; shows the plan before creating anything |
| `/factory <anything>` | ask about jobs, give feedback on a PR waiting for you, or file a new feature |

- **Who builds what.** Every factory issue is assigned to one person, and each person's factory only takes their own issues, so two people never build the same issue. Never take an issue assigned to someone else.
- **Order.** A task that needs another one says `Depends on #n` and stays unlabeled; `/factory run` labels it once `#n` is closed by a merged PR.
- **Record.** Each PR carries the job's record (intake, spec, build, reviews, checks, decision) in `docs/factory-history/issue-<n>/`. Only the factory writes there.
- **Branches.** The factory pushes `factory/<job-id>` branches and opens PRs against `develop`; this is the only exception to the branch-name rule above.
- **Worktrees.** Each job works in its own git worktree, a full checkout of the repo at `.worktrees/<job-id>` (gitignored). A tool run from the repo root that doesn't read `.gitignore` sees those copies too; exclude `.worktrees/` in its config. **Sibling repos are relative to the main checkout, not to the worktree**: from a worktree, the shared docs are at `<main checkout>/../monedasegura-infra/docs/`.
- **Antigravity.** Use the App or the CLI (custom subagents aren't in the IDE yet), from the repo root: `agy --model <id>`, with an id from `agy models` (Gemini 4 Argon if your plan has it, otherwise Gemini 3.8 Flash), then the same `/factory` commands. The agents in `.agents/agents/` are generated from `.claude/agents/` by `factory/bin/sync-agents`; edit the `.claude/agents/` file and run it, never edit `.agents/agents/` by hand.
- **License.** The factory comes from ZazenCodes' software factory v2 (GPLv3, see `factory/LICENSE`).

### This repo (monedasegura-decision-service)

- **Team.** Nicolás (`@nickkmm`) owns this repo: the planner assigns every task to him, and he runs `/factory divide` and reviews.
- **Contract.** `../monedasegura-infra/docs/api/decision-api.yaml` is what this service implements and `scoring-api.yaml` is what it calls; `model.md` is the schema it owns. Issues quote the sections they need, but the docs win if they disagree.
- **Tests.** Every task adds tests for its acceptance criteria and keeps `./mvnw -B verify` green. The scoring-service, Kafka and Redis may not be running: tests stub them; never require the full stack for the gate.
- **Endpoints.** Get the current user's id from `rbac.CurrentUser.id()`. Throw the `web` exceptions (`NotFoundException`, `ConflictException`, `BusinessForbiddenException`, `IdempotencyKeyReusedException`, `ServiceUnavailableException` for 503, and `FieldValidationException` for 400 field errors that bean validation cannot see, such as rule conditions); `web.ApiExceptionHandler` turns them into problem+json. Lists take a `@Valid web.PageParams` and return `web.PageResponse`.
- **Scoring.** Call `scoring.ScoringClient.score`: it never throws and returns a `ScoreOutcome`. Treat `Unavailable` as rules-only and set `degraded`. Tests stub the scoring-service with a JDK `HttpServer` (see `ScoringClientTests`).
- **Models.** Call the scoring-service's `/health`, `/active-model` and `/retrain` through `scoring.ScoringModelClient`: it skips the circuit breaker, never throws and returns typed results. `model.ModelActivationService.activate` is the only way to change which version is `ACTIVE`. `scoring.ScoringHealth` holds the last `/health` snapshot. `ModelSync` re-sends the `ACTIVE` version every 30 s when `scoring.model-sync.enabled` is true; it is off in tests, so call `ModelSync.sync()` directly. Retraining goes only through `model.RetrainingService.run`, which holds the one-run lock and applies the quality gate; its training rows come from `model.TrainingSetBuilder`, which caches the seed rows. The daily cron (`retraining.schedule-enabled`) and the startup bootstrap (`retraining.bootstrap-enabled`) are off in tests, so call `run` directly. `web.ServiceUnavailableException` gives 503.
- **Auth in tests.** Get users and tokens from the `rbac.TestAuth` helper (`@Import(TestAuth.class)`), and test each 403 path with a user whose roles lack the permission.
- **Rules.** Evaluate rules through `rule.RuleEvaluator` and validate conditions with `rule.ConditionValidator`. Any code that changes a rule version's status must call `rule.ActiveRuleCache.invalidate()`. Rule lifecycle changes go through `rule.RuleService`, which locks the rule row and invalidates `ActiveRuleCache` after commit. Backtests go through `rule.BacktestService`, which matches with `RuleEvaluator`'s condition logic and stores the result in `backtest_json`.
- **Decisions.** A transaction is decided only through `decision.DecisionPipeline.submit`. Customer personal data goes out only through `customer.CustomerMasker`. Post-commit work (Redis, Kafka) listens to `decision.TransactionCommittedEvent` and `decision.DecisionCommittedEvent` with `@TransactionalEventListener(phase = AFTER_COMMIT)`.
- **Cases.** Case state changes (take, resolve) go through the conditional updates in `cases.FraudCaseRepository`, called from `cases.CaseService`, so concurrent requests change a case at most once; resolving never touches the transaction or decision. Case responses mask the customer with `customer.CustomerMasker`, and the case detail's `decision` is built by `decision.TransactionQueries.response`, the same mapping as `GET /transactions/{id}`. Who sees `scenario` is decided by `transaction.ScenarioAccess`.
- **Kafka.** `decision.DecisionPublisher` publishes every committed decision (ORIGINAL and REEVALUATION) to the `decisions` topic after commit and off the request thread (`@Async`); a failed send is logged, never thrown. Re-evaluation of degraded decisions goes only through `decision.ReevaluationService.reevaluate`, which is idempotent (at most one REEVALUATION per transaction); the Kafka listener and `decision.DegradedDecisionSweeper` both call it. Tests get Kafka from `TestcontainersConfiguration`; the listener (`spring.kafka.listener.auto-startup`) and the sweeper (`reevaluation.sweeper.enabled`) are off in tests, so a test that needs them starts the listener container or calls `sweep()` itself.
- **Session events.** A session event is stored only through `customer.SessionEventService.submit`, and every device (from a transaction or a session event) is resolved through `customer.DeviceRegistry`. Post-commit work (the Redis `cust:{id}:auth` set) listens to `customer.SessionEventCommittedEvent` with `@TransactionalEventListener(phase = AFTER_COMMIT)`.
- **Feature store.** `feature.FeatureService` gets the recent-activity features from `feature.RoutingRecentActivitySource`: Redis (`feature.RedisRecentActivitySource`) when it can give the exact Postgres answer, otherwise `feature.PostgresRecentActivitySource`. `features.recent-source` (`redis | postgres`) switches the reads; the post-commit Redis writes always run. Tests default to `postgres`; a test that needs Redis sets `features.recent-source=redis` and writes its facts through the real endpoints or the committed events, never through SQL. Code that inserts `transaction` or `session_event` rows outside `decision.DecisionWriter` or `customer.SessionEventWriter` (a seed or bulk loader) must delete `features:ready`, so the next request triggers a rebuild.
- **Simulator.** `simulator.SimulatorService` submits every generated event through `decision.DecisionPipeline.submit` and `customer.SessionEventService.submit`, one at a time, in `occurredAt` order and with a fresh idempotency key each; it never wraps a run in one database transaction. Its only source of randomness is the `java.util.random.RandomGenerator` bean of `simulator.SimulatorConfiguration`, so tests seed it with a `@Primary` bean. Customers leave the service, including `GET /customers` and the simulator's result, only through `customer.CustomerMasker`.
- **Dashboard.** `dashboard.DashboardController` serves `GET /dashboard/metrics`. The decision stats come from one aggregate query in `dashboard.DashboardService` over the ORIGINAL decisions in `[from, to)`; the model data comes from `model.ModelRegistry.active()` and `newest()`, and the alerts read `scoring.ScoringStatus`, `scoring.ScoringHealth` (its `noActiveModelSince`) and `feature.OnlineStoreStatus`. Tests use explicit windows far from other tests' data, and mock `ScoringStatus` and `OnlineStoreStatus` with `@MockitoBean`.
<!-- factory:end -->
