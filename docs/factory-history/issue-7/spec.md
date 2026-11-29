# Postgres schema, Flyway V1/V2, JPA entities and Testcontainers

> Issue #7: Add the Postgres schema, Flyway migrations, JPA entities and test containers

## Summary
- Intake accepted the issue unchanged (risk high, surface security). This spec turns it into requirements the builder can check against `docs/model.md`.
- Flyway `V1__schema.sql` creates the 15 tables of model.md §2. `V2__seed_rbac_and_rules.sql` seeds the RBAC catalog (§4), two inactive system users and the 5 initial rules.
- Each table gets a JPA entity and a Spring Data repository in its module package. Hibernate runs with `ddl-auto: validate`, so any mismatch between the SQL and the mapping fails the build.
- A shared `TestcontainersConfiguration` (Postgres 16.6) backs new schema and repository tests and the two existing tests.
- V1 and V2 can't be edited after merge, so the column-by-column choices (nullability in particular) are listed under Assumptions for the approver.

## Context
- The repo is still a skeleton:
  - `src/main/java/com/monedasegura/decision/DecisionServiceApplication.java` is the only main class.
  - `src/main/resources/application.yml` sets the app name, port 8080, context path `/api/v1` and actuator `health,info` with probes.
  - Tests: `src/test/java/com/monedasegura/decision/DecisionServiceApplicationTests.java` (context loads) and `HealthEndpointTests.java` (GET `/api/v1/actuator/health` returns 200 with `"status":"UP"`).
  - `pom.xml` uses the `spring-boot-starter-parent` 4.1.2 parent with the Boot 4 modular starters: `spring-boot-starter-webmvc`, `-actuator`, `-validation`, and their `-test` counterparts.
- No package, entity, migration or datasource exists yet.
- Shared spec (the docs win if anything disagrees): `<main checkout>/../monedasegura-infra/docs/`, which is `C:/Users/nicol/OneDrive/Documentos/icesi/securemoney/monedasegura-infra/docs/`.
  - `model.md` §2 has the tables, types, lengths, FKs, uniques and indexes.
  - `model.md` §4 has the RBAC catalog and §5 the score-rule seed.
  - `model.md` already includes `rule_version.rejection_reason` and the nullable `transaction.device_id` with its CHECK.
  - `api/decision-api.yaml` lines ~825-840 list the enum value sets and their names (`Verdict`, `DecisionKind`, `TransactionType`, `TransactionSource`, `Scenario`, `SessionEventType`, `CaseStatus`, `CaseLabel`, `RuleAction`, `RuleStatus`, `ModelStatus`, `ModelTrigger`, `RoleCode`, `PermissionCode`). `deviceOs` is `[ANDROID, IOS]`.
  - In the API, `category`, `counterparty`, `deviceOs` and `ipAddress` are optional on input.
- `../monedasegura-infra/docker-compose.yml` already sets the app's datasource through the `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME` and `SPRING_DATASOURCE_PASSWORD` environment variables, using the image `postgres:16.6-alpine`.
- `factory/checks.sh` runs `./mvnw -B verify`. CI (`.github/workflows/ci.yml`) also runs `docker build`.
- The `Dockerfile` packages with `-DskipTests`, so the image build needs no database.
- Spring Boot 4 notes:
  - Flyway autoconfiguration needs the `spring-boot-starter-flyway` module starter. Postgres support needs `org.flywaydb:flyway-database-postgresql`.
  - Boot 4 manages Testcontainers 2.x. Its artifacts are `org.testcontainers:testcontainers-postgresql` and `org.testcontainers:testcontainers-junit-jupiter`, and the container class is `org.testcontainers.postgresql.PostgreSQLContainer`. Use whatever the BOM manages; declare no versions.
  - Postgres 16 has `gen_random_uuid()` built in, so no extension is needed.
- SQL keywords: `transaction`, `role` and `trigger` are non-reserved keywords in Postgres, so they work unquoted in DDL. Quoting them in the JPA mapping (for example `@Table(name = "\"transaction\"")`) is acceptable if Hibernate needs it. Either way, `validate` must pass.

## Requirements

### Dependencies (`pom.xml`)
1. Add these dependencies, all without explicit versions (the Boot BOM manages them):
   - `spring-boot-starter-data-jpa`
   - `spring-boot-starter-flyway`
   - `org.flywaydb:flyway-database-postgresql`
   - `org.postgresql:postgresql` with `runtime` scope
   - test scope: `spring-boot-testcontainers`, the Testcontainers PostgreSQL module and the Testcontainers JUnit Jupiter module

### Configuration (`application.yml`)
2. Set these keys in `src/main/resources/application.yml`:
   - `spring.datasource.url`, `username` and `password` as `${SPRING_DATASOURCE_URL}`, `${SPRING_DATASOURCE_USERNAME}` and `${SPRING_DATASOURCE_PASSWORD}` placeholders with no default value, or left out so that Boot's relaxed binding reads the environment. No host, user or password literal may appear in the file.
   - `spring.jpa.hibernate.ddl-auto: validate`
   - `spring.jpa.open-in-view: false`
   - `spring.jpa.properties.hibernate.jdbc.time_zone: UTC`
   - Keep the existing keys (context path, actuator).

### `V1__schema.sql` (`src/main/resources/db/migration/`)
3. Create the 15 tables with the exact names, column names, types and lengths of model.md §2: `app_user`, `role`, `permission`, `user_role`, `role_permission`, `customer`, `device`, `session_event`, `transaction`, `decision`, `model_version`, `rule`, `rule_version`, `decision_rule_hit`, `fraud_case`.
   - Every `id` is `uuid PRIMARY KEY DEFAULT gen_random_uuid()`.
   - Every FK listed in model.md §2 is a `REFERENCES` constraint.
4. Defaults:
   - `customer.country` defaults to `'CO'`.
   - `transaction.currency` defaults to `'COP'`.
   - Booleans: `app_user.active`, `decision.degraded`, `decision_rule_hit.matched` and `decision_rule_hit.shadow` are `NOT NULL`. Give `degraded` and `shadow` a default of `false`.
   - `created_at`, `assigned_at` and `first_seen_at` default to `now()`. All timestamps are `timestamptz`.
5. Nullability: every column is `NOT NULL` except the ones below, each traced to model.md or the API:
   - `device.os`
   - `session_event.ip_address`
   - `transaction.device_id`, `transaction.category`, `transaction.counterparty`, `transaction.scenario`
   - `decision.model_version_id`, `decision.score`
   - `model_version.trained_by_id`
   - `rule.description`
   - `rule_version.approved_by_id`, `approved_at`, `backtest_json`, `rejection_reason`
   - `fraud_case.assigned_to_id`, `label`, `notes`, `resolved_at`
6. Unique constraints:
   - single columns: `app_user.email`, `role.code`, `permission.code`, `device.fingerprint`, `session_event.idempotency_key`, `transaction.idempotency_key`, `model_version.artifact_uri`, `rule.code`, `fraud_case.decision_id`
   - column pairs: `user_role(user_id, role_id)`, `role_permission(role_id, permission_id)`, `rule_version(rule_id, version)`
7. Indexes:
   - on both `session_event` and `transaction`: (`device_id`, `occurred_at`), (`customer_id`, `device_id`) and (`customer_id`, `occurred_at`)
   - `decision(transaction_id)`, `decision_rule_hit(decision_id)` and `decision_rule_hit(rule_version_id)`
8. CHECK constraints for every enum column, using exactly model.md's values. The column then allows NULL only where requirement 5 says so.
   - `device.os`: ANDROID, IOS
   - `session_event.event_type`: LOGIN_OK, LOGIN_FAILED, PASSWORD_CHANGED, DEVICE_REGISTERED
   - `transaction.type`: DEBIT, CREDIT, TRANSFER, BALANCE_QUERY
   - `transaction.source`: SEED_DATASET, SIMULATOR
   - `transaction.scenario`: NORMAL, DATASET_FRAUD, CARD_FRAUD, ORIGINATION, ATO
   - `decision.kind`: ORIGINAL, REEVALUATION
   - `decision.verdict`: APPROVE, REVIEW, BLOCK
   - `model_version.trigger`: SCHEDULED, MANUAL
   - `model_version.status`: CANDIDATE, ACTIVE, RETIRED
   - `rule_version.action`: REVIEW, BLOCK
   - `rule_version.status`: DRAFT, SHADOW, PENDING_APPROVAL, ACTIVE, RETIRED
   - `fraud_case.status`: OPEN, IN_REVIEW, RESOLVED
   - `fraud_case.label`: CONFIRMED_FRAUD, DISMISSED
   - `role.code`: ANALYST, RISK_LEAD, DATA_SCIENTIST, AUDITOR, ADMIN
   - `permission.code`: the 10 codes of §4
9. Extra CHECKs:
   - `transaction`: `device_id IS NOT NULL OR source = 'SEED_DATASET'`
   - `rule_version`: `approved_by_id IS NULL OR approved_by_id <> created_by_id`

### `V2__seed_rbac_and_rules.sql`
10. Insert the 10 permissions of model.md §4, each with a short English description taken from its "Allows" column.
11. Insert the 5 roles, each with an English display `name`. The `role_permission` rows must match §4 exactly:
    - ANALYST: CASE_READ, CASE_RESOLVE, RULE_READ, MODEL_READ, DASHBOARD_READ (5)
    - RISK_LEAD: the ANALYST five plus RULE_WRITE and RULE_APPROVE (7)
    - DATA_SCIENTIST: MODEL_READ, MODEL_TRAIN, RULE_READ, CASE_READ, DASHBOARD_READ (5)
    - AUDITOR: CASE_READ, RULE_READ, MODEL_READ, DASHBOARD_READ (4)
    - ADMIN: all 10
12. Insert the two system users with `active = false`, `password_hash = '!'` and no `user_role` rows:
    - full name "Seed author", email `seed.author@monedasegura.local`
    - full name "Seed approver", email `seed.approver@monedasegura.local`
13. Insert the 5 rules (code, name, condition, action) from the issue. Each gets exactly one `rule_version` with:
    - `version = 1`, `status = 'ACTIVE'`
    - `created_by_id` = Seed author and `approved_by_id` = Seed approver
    - `approved_at = now()`, `backtest_json` NULL, `rejection_reason` NULL
    - `condition_json` byte-for-byte equivalent (as jsonb) to the issue's JSON

    The rules:
    - `SCORE_BLOCK` "Block on high score" → `BLOCK`
    - `SCORE_REVIEW` "Review on medium score" → `REVIEW`
    - `VELOCITY_1H` "Velocity in one hour" → `BLOCK`
    - `HIGH_AMOUNT_NEW_DEVICE` "High amount on a new device" → `REVIEW`
    - `ATO_FAILED_LOGINS` "Failed logins on a new device" → `BLOCK`

    Look up foreign keys by code or email in subqueries, never by hard-coded UUIDs.

### Entities and repositories
14. Add one `@Entity` per table under `com.monedasegura.decision.<module>`, each with a `JpaRepository<Entity, UUID>`:
    - `rbac`: `AppUser`, `Role`, `Permission`, `UserRole`, `RolePermission`
    - `customer`: `Customer`, `Device`, `SessionEvent`
    - `transaction`: `Transaction`
    - `decision`: `Decision`, `DecisionRuleHit`
    - `model`: `ModelVersion`
    - `rule`: `Rule`, `RuleVersion`
    - `cases`: `FraudCase`

    Repository names follow `<Entity>Repository`. Use these finder methods; the repository test needs the first two:
    - `TransactionRepository.findByIdempotencyKey`
    - `SessionEventRepository.findByIdempotencyKey`
    - `RuleRepository.findByCode`
    - `AppUserRepository.findByEmail`
15. Mapping rules:
    - Ids are `UUID`, generated by the database or with `@GeneratedValue(strategy = GenerationType.UUID)`.
    - FKs are `@ManyToOne(fetch = LAZY)` (`@OneToOne` is fine for `FraudCase.decision`).
    - `Transaction.device`, `Decision.modelVersion`, `ModelVersion.trainedBy`, `RuleVersion.approvedBy` and `FraudCase.assignedTo` are `optional = true`.
16. Enum columns map with `@Enumerated(EnumType.STRING)` to Java enums named exactly: `Verdict`, `DecisionKind`, `TransactionType`, `TransactionSource`, `Scenario`, `SessionEventType`, `CaseStatus`, `CaseLabel`, `RuleAction`, `RuleStatus`, `ModelStatus`, `ModelTrigger`, `DeviceOs`, `RoleCode`, `PermissionCode`. Each enum's values match the CHECK in requirement 8 and lives in the package of the entity that owns it. `Verdict` and `DecisionKind` go in `decision`; `RoleCode` and `PermissionCode` go in `rbac`.
17. Other types:
    - `jsonb` columns (`features_json`, `metrics_json`, `backtest_json`, `condition_json`) map as `Map<String, Object>` with `@JdbcTypeCode(SqlTypes.JSON)`.
    - `ip_address` maps to a `String` with `@ColumnTransformer(write = "?::inet")`. Reading it back must return the same dotted IPv4 text, for example with `read = "host(ip_address)"` or an equivalent cast.
    - `amount` and `score` are `BigDecimal`. Latitude and longitude are `Double`/`double`. All timestamps are `Instant`.
    - `char(n)` columns (`country`, `currency`, `artifact_sha256`) must pass Hibernate `validate`, for example with `@JdbcTypeCode(SqlTypes.CHAR)` or `columnDefinition`.
18. Hibernate `validate` must accept every entity against the migrated schema.

### Test infrastructure and tests
19. Add `src/test/java/com/monedasegura/decision/TestcontainersConfiguration.java`. It is a `@TestConfiguration(proxyBeanMethods = false)` that exposes a `@Bean @ServiceConnection PostgreSQLContainer` built from `postgres:16.6-alpine`.
20. `DecisionServiceApplicationTests` and `HealthEndpointTests` add `@Import(TestcontainersConfiguration.class)` and keep their assertions unchanged.
21. Add `SchemaMigrationTests`, a `@SpringBootTest` importing the configuration and querying through `JdbcTemplate`. It covers acceptance criteria 2 and 3.
22. Add a repository test, for example `PersistenceRepositoryTests` under the root test package or `transaction`, using `@SpringBootTest` or `@DataJpaTest` with the shared configuration. It covers acceptance criterion 4.

### Docs
23. Update `AGENTS.md`:
    - Under "Rules for this repo", add one bullet: migrations live in `src/main/resources/db/migration`, a merged `V<n>` is never edited, and new changes go in the next `V<n>`.
    - Under "Commands", note that `./mvnw verify` needs a running Docker for Testcontainers.
24. In `README.md`, change the "Run" section to say that tests need Docker and that `spring-boot:run` needs the `SPRING_DATASOURCE_*` variables (or the infra compose stack).

## Acceptance criteria
1. On an empty Testcontainers Postgres, Flyway applies V1 and V2 and Hibernate `validate` accepts every entity. To verify, run `./mvnw -B verify` with Docker running: it passes, and the test logs show Flyway migrating to version 2 with no schema-validation error.
2. `SchemaMigrationTests` asserts these points. Verify by running `./mvnw -B test -Dtest=SchemaMigrationTests`.
   - All 15 tables exist in `information_schema.tables` (schema `public`).
   - `permission` has 10 rows and `role` has 5.
   - The `role_permission` counts per role code are ANALYST 5, RISK_LEAD 7, DATA_SCIENTIST 5, AUDITOR 4, ADMIN 10.
3. `SchemaMigrationTests` also checks the rules, run with the same command as criterion 2.
   - The rules `SCORE_BLOCK`, `SCORE_REVIEW`, `VELOCITY_1H`, `HIGH_AMOUNT_NEW_DEVICE` and `ATO_FAILED_LOGINS` exist.
   - Each has exactly one `rule_version`, with `status = 'ACTIVE'`, `version = 1` and `approved_by_id <> created_by_id`.
   - Inserting a `rule_version` with `approved_by_id = created_by_id` throws a `DataIntegrityViolationException` (or a `DataAccessException` subtype).
4. The repository test passes. Verify by running `./mvnw -B test` and checking the result for that test class.
   - It saves and reloads (after flushing and clearing, or in a new transaction) these entities with their fields intact:
     - a `Transaction` with a device, including `amount` as `BigDecimal`, the enums and `occurredAt`
     - a `Decision` whose `featuresJson` is a non-empty map
     - a `SessionEvent` with `ipAddress = "203.0.113.7"`, which reads back as `"203.0.113.7"`
   - Saving a second `Transaction` with the same `idempotencyKey` and flushing throws `DataIntegrityViolationException`.
5. `HealthEndpointTests` still returns 200 with `"status":"UP"` at `/api/v1/actuator/health`, and `DecisionServiceApplicationTests` still loads the context. Both import `TestcontainersConfiguration`. Verify with `./mvnw -B test`.
6. `docker build -t monedasegura/decision-service:ci .` succeeds.
7. `src/main/resources/application.yml` contains `ddl-auto: validate`, `open-in-view: false` and `time_zone: UTC`, and holds no datasource literal (no `jdbc:postgresql://host`, user or password values). Verify by reading the file.
8. `V1__schema.sql` contains the CHECKs `device_id IS NOT NULL OR source = 'SEED_DATASET'` and `approved_by_id IS NULL OR approved_by_id <> created_by_id`, and `rejection_reason text`. Verify by reading the file.
9. The doc changes of requirements 23 and 24 are present in `AGENTS.md` and `README.md`.

## Out of scope
- REST endpoints, controllers, DTOs, Spring Security, JWT and business services (rule evaluation, features, decisions, cases).
- Redis, Kafka and scoring-service clients or containers. Later tasks add their containers to `TestcontainersConfiguration`.
- Demo or login-capable users, and `user_role` rows for the seed users. Demo users come with the auth task.
- Customer, device, transaction or decision seed data (the scoring-service seed job loads it). No model_version seed.
- Any migration beyond V1 and V2, and any change to `../monedasegura-infra` or other repos.
- Editing `factory/checks.sh`, `factory/config.json` or `.github/workflows/ci.yml`.
- Extra options such as `ddl-auto` profiles, H2 fallbacks, auditing listeners, Lombok or MapStruct, unless needed to meet a requirement.

## Assumptions
- Nullability (requirement 5): model.md doesn't spell out NOT NULL per column. Columns are NOT NULL unless model.md says null is meaningful (degraded, unapproved, unassigned, unresolved), or the API makes the input optional (`category`, `counterparty`, `deviceOs`, `ipAddress`). This is permanent once merged, so the approver should confirm it.
- `transaction.scenario` is nullable. The API's `TransactionInput` carries no scenario, so a live transaction may not have one. This is the main product-sensitive call.
- No CHECK on `customer.country`, `transaction.currency` or `model_version.algorithm`. They are "MVP only" values with defaults, not enum types in the API's `components` list (except `algorithm`, which is a single value), and model.md says `country` is meant to grow.
- `decision.degraded` and `decision_rule_hit.shadow` default to `false`, and the creation timestamps default to `now()`. These are harmless conveniences that don't change the contract.
- Seed role display names are English: Analyst, Risk lead, Data scientist, Auditor, Administrator. Permission descriptions are paraphrased from model.md §4. The policy says everything is English, and the app translates the codes.
- The seed users get no roles. They are inactive and exist only to satisfy `created_by_id` and `approved_by_id`.
- `ip_address` reads back through `host(ip_address)`, so a stored IPv4 returns without the `/32` suffix. The repository test asserts this round-trip.
