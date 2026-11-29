DECISION: ACCEPT
RISK: high
SURFACES: security
RESCOPED: no

## Summary
- Accepted as written. This is the foundation task: Flyway migrations V1/V2, JPA entities and repositories, and Testcontainers test setup.
- Checked against `monedasegura-infra/docs/model.md`. It already has the 2026-11-28 changes (`rule_version.rejection_reason`, nullable `transaction.device_id` with its CHECK), so the docs don't need to change first.
- The features the seed rules use (`tx_count_1h`, `amount`, `is_new_device`, `failed_logins_1h`) are all in `docs/features.md`.
- Risk is high because migrations can't be edited after merge (V1/V2 are permanent). It is marked security because it seeds the RBAC catalog and the system users.

## Scope
Build exactly what the issue specifies:
- **Dependencies**: Spring Data JPA, the Boot 4 Flyway starter plus `flyway-database-postgresql`, the PostgreSQL driver (runtime), and for tests `spring-boot-testcontainers` plus the Testcontainers PostgreSQL and JUnit modules. All versions come from the Boot BOM.
- **Configuration**: the datasource comes only from the `SPRING_DATASOURCE_*` environment variables, with no default credentials. Also `ddl-auto: validate`, `open-in-view: false` and JDBC time zone UTC.
- **`V1__schema.sql`**: the 15 tables of model.md §2 with exact types, lengths, nullability, FKs, unique constraints and the indexes listed in the issue. Also:
  - a CHECK for every enum column, using model.md's values
  - `gen_random_uuid()` defaults on UUID ids
  - defaults `customer.country = 'CO'` and `transaction.currency = 'COP'`
  - `device.os` nullable
  - `transaction.device_id` nullable, with CHECK `device_id IS NOT NULL OR source = 'SEED_DATASET'`
  - `rule_version.rejection_reason text NULL`
  - CHECK `approved_by_id IS NULL OR approved_by_id <> created_by_id` on `rule_version`
- **`V2__seed_rbac_and_rules.sql`**:
  - the 10 permissions and 5 roles of model.md §4, with the exact role-to-permission mapping (5/7/5/4/10)
  - two inactive system users with `password_hash = '!'`: Seed author and Seed approver
  - the 5 seed rules (`SCORE_BLOCK`, `SCORE_REVIEW`, `VELOCITY_1H`, `HIGH_AMOUNT_NEW_DEVICE`, `ATO_FAILED_LOGINS`), each with one ACTIVE version 1, created by Seed author and approved by Seed approver, with the conditions and actions given in the issue
- **Entities and repositories**:
  - one JPA entity per table plus a Spring Data repository, in the module packages the issue names
  - enums stored as strings
  - `jsonb` mapped as `Map<String, Object>` via `@JdbcTypeCode(SqlTypes.JSON)`
  - `inet` mapped to a `String` written with `?::inet`
  - `BigDecimal` for `amount` and `score`, `Instant` for timestamps
  - `Transaction.device` optional
- **Tests**:
  - a shared `TestcontainersConfiguration` with `postgres:16.6-alpine` via `@ServiceConnection`
  - `SchemaMigrationTests` covering acceptance criteria 2 and 3
  - a repository test covering criterion 4: round-trip of Transaction, Decision with `features_json` and SessionEvent with IPv4, plus a duplicate `idempotency_key` raising `DataIntegrityViolationException`
  - the two existing tests keep passing with health `UP`, and `docker build` succeeds

Left out, as the issue says: REST endpoints, security, business services, Redis and Kafka, demo users, and customer or transaction seed data.

Notes for the spec writer:
- `transaction`, `role` and `trigger` are table or column names that are keywords in SQL. Make sure the Hibernate mapping and the SQL handle them, for example with quoting where needed.
- Testcontainers needs Docker on the machine that runs the gate.

## Why
The issue is detailed and matches `docs/model.md` §2, §4 and §5 in the sibling infra repo, which are the documents that decide. This repo is still a skeleton (only `DecisionServiceApplication`, a health test and a plain `pom.xml` and `application.yml`), so nothing conflicts with it. The change is large but mostly mechanical. Splitting it would leave `ddl-auto: validate` without entities, or entities without tables, so it is best reviewed as one PR.
