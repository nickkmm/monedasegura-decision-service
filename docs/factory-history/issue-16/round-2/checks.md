GATE: PASS
COMMIT: 946492ce81c1f99318896d98ed884abe7e73a446

## Summary
- checks.sh passed in 244s
- Protected paths: none changed
- Commit 946492c

## Protected paths
None changed.

## checks.sh
Exit 0 in 244s. Last 80 lines of checks.log:

```
( ( )\___ | '_ | '_| | '_ \/ _` | \ \ \ \
 \\/  ___)| |_)| | | | | || (_| |  ) ) ) )
  '  |____| .__|_| |_|_| |_\__, | / / / /
 =========|_|==============|___/=/_/_/_/

 :: Spring Boot ::                (v4.1.2)

2026-11-29T14:30:12.543-05:00  INFO 5628 --- [decision-service] [           main] c.m.d.t.TransactionIngestionTests        : Starting TransactionIngestionTests using Java 21.0.13.1 with PID 5628 (started by nicol in C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\011-implement-post-session-events)
2026-11-29T14:30:12.543-05:00  INFO 5628 --- [decision-service] [           main] c.m.d.t.TransactionIngestionTests        : No active profile set, falling back to 1 default profile: "default"
2026-11-29T14:30:12.832-05:00  INFO 5628 --- [decision-service] [           main] .s.d.r.c.RepositoryConfigurationDelegate : Bootstrapping Spring Data JPA repositories in DEFAULT mode.
2026-11-29T14:30:12.861-05:00  INFO 5628 --- [decision-service] [           main] .s.d.r.c.RepositoryConfigurationDelegate : Finished Spring Data repository scanning in 26 ms. Found 15 JPA repository interfaces.
2026-11-29T14:30:12.922-05:00  INFO 5628 --- [decision-service] [           main] tc.postgres:16.6-alpine                  : Creating container for image: postgres:16.6-alpine
2026-11-29T14:30:15.408-05:00  INFO 5628 --- [decision-service] [           main] tc.postgres:16.6-alpine                  : Container postgres:16.6-alpine is starting: 9acdf8744f78dec2ab9d16e7f82f3bc03c561f998c6354afcf3d025826611fdc
2026-11-29T14:30:23.127-05:00  INFO 5628 --- [decision-service] [           main] tc.postgres:16.6-alpine                  : Container postgres:16.6-alpine started in PT10.2045244S
2026-11-29T14:30:23.127-05:00  INFO 5628 --- [decision-service] [           main] tc.postgres:16.6-alpine                  : Container is started (JDBC URL: jdbc:postgresql://localhost:52797/test?loggerLevel=OFF)
2026-11-29T14:30:23.230-05:00  INFO 5628 --- [decision-service] [           main] org.flywaydb.core.FlywayExecutor         : Database: jdbc:postgresql://localhost:52797/test?loggerLevel=OFF (PostgreSQL 16.6)
2026-11-29T14:30:23.252-05:00  INFO 5628 --- [decision-service] [           main] o.f.c.i.s.JdbcTableSchemaHistory         : Schema history table "public"."flyway_schema_history" does not exist yet
2026-11-29T14:30:23.252-05:00  INFO 5628 --- [decision-service] [           main] o.f.core.internal.command.DbValidate     : Successfully validated 2 migrations (execution time 00:00.005s)
2026-11-29T14:30:23.261-05:00  INFO 5628 --- [decision-service] [           main] o.f.c.i.s.JdbcTableSchemaHistory         : Creating Schema History table "public"."flyway_schema_history" ...
2026-11-29T14:30:23.289-05:00  INFO 5628 --- [decision-service] [           main] o.f.core.internal.command.DbMigrate      : Current version of schema "public": << Empty Schema >>
2026-11-29T14:30:23.294-05:00  INFO 5628 --- [decision-service] [           main] o.f.core.internal.command.DbMigrate      : Migrating schema "public" to version "1 - schema"
2026-11-29T14:30:23.381-05:00  INFO 5628 --- [decision-service] [           main] o.f.core.internal.command.DbMigrate      : Migrating schema "public" to version "2 - seed rbac and rules"
2026-11-29T14:30:23.401-05:00  INFO 5628 --- [decision-service] [           main] o.f.core.internal.command.DbMigrate      : Successfully applied 2 migrations to schema "public", now at version v2 (execution time 00:00.092s)
2026-11-29T14:30:23.420-05:00  INFO 5628 --- [decision-service] [           main] org.hibernate.orm.jpa                    : HHH008540: Processing PersistenceUnitInfo [name: default]
2026-11-29T14:30:23.440-05:00  INFO 5628 --- [decision-service] [           main] o.s.o.j.p.SpringPersistenceUnitInfo      : No LoadTimeWeaver setup: ignoring JPA class transformer
2026-11-29T14:30:23.440-05:00  INFO 5628 --- [decision-service] [           main] com.zaxxer.hikari.HikariDataSource       : HikariPool-9 - Starting...
2026-11-29T14:30:23.454-05:00  INFO 5628 --- [decision-service] [           main] com.zaxxer.hikari.pool.HikariPool        : HikariPool-9 - Added connection org.postgresql.jdbc.PgConnection@370349f
2026-11-29T14:30:23.454-05:00  INFO 5628 --- [decision-service] [           main] com.zaxxer.hikari.HikariDataSource       : HikariPool-9 - Start completed.
2026-11-29T14:30:23.461-05:00  INFO 5628 --- [decision-service] [           main] org.hibernate.orm.connections.pooling    : HHH10001005: Database info:
	Database JDBC URL [jdbc:postgresql://localhost:52797/test?loggerLevel=OFF]
	Database driver: PostgreSQL JDBC Driver
	Database dialect: PostgreSQLDialect
	Database version: 16.6
	Default catalog/schema: test/public
	Autocommit mode: undefined/unknown
	Isolation level: READ_COMMITTED [default READ_COMMITTED]
	JDBC fetch size: none
	Pool: DataSourceConnectionProvider
	Minimum pool size: undefined/unknown
	Maximum pool size: undefined/unknown
2026-11-29T14:30:23.561-05:00  INFO 5628 --- [decision-service] [           main] org.hibernate.orm.core                   : HHH000489: No JTA platform available (set 'hibernate.transaction.jta.platform' to enable JTA platform integration)
2026-11-29T14:30:23.587-05:00  INFO 5628 --- [decision-service] [           main] j.LocalContainerEntityManagerFactoryBean : Initialized JPA EntityManagerFactory for persistence unit 'default'
2026-11-29T14:30:23.969-05:00  INFO 5628 --- [decision-service] [           main] o.s.b.t.m.w.SpringBootMockServletContext : Initializing Spring TestDispatcherServlet ''
2026-11-29T14:30:23.969-05:00  INFO 5628 --- [decision-service] [           main] o.s.t.web.servlet.TestDispatcherServlet  : Initializing Servlet ''
2026-11-29T14:30:23.973-05:00  INFO 5628 --- [decision-service] [           main] o.s.b.a.e.web.EndpointLinksResolver      : Exposing 2 endpoints beneath base path '/actuator'
2026-11-29T14:30:23.978-05:00  INFO 5628 --- [decision-service] [           main] o.s.t.web.servlet.TestDispatcherServlet  : Completed initialization in 9 ms
2026-11-29T14:30:23.998-05:00  INFO 5628 --- [decision-service] [           main] c.m.d.t.TransactionIngestionTests        : Started TransactionIngestionTests in 11.49 seconds (process running for 220.909)
2026-11-29T14:30:24.967-05:00  WARN 5628 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction b54a0ca8-8b95-4ffb-8d5d-d05455883d77 (NO_MODEL): org.springframework.web.client.HttpServerErrorException$ServiceUnavailable
[INFO] Tests run: 13, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 13.20 s -- in com.monedasegura.decision.transaction.TransactionIngestionTests
[INFO] Running com.monedasegura.decision.web.ErrorHandlingTests
2026-11-29T14:30:25.660-05:00  INFO 5628 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.ErrorHandlingTests]: ErrorHandlingTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T14:30:25.676-05:00  INFO 5628 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.ErrorHandlingTests
2026-11-29T14:30:25.677-05:00  INFO 5628 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.ErrorHandlingTests]: ErrorHandlingTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T14:30:25.682-05:00  INFO 5628 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.ErrorHandlingTests
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.647 s -- in com.monedasegura.decision.web.ErrorHandlingTests
[INFO] Running com.monedasegura.decision.web.SecurityErrorTests
2026-11-29T14:30:26.307-05:00  INFO 5628 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.SecurityErrorTests]: SecurityErrorTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T14:30:26.314-05:00  INFO 5628 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.SecurityErrorTests
2026-11-29T14:30:26.314-05:00  INFO 5628 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.SecurityErrorTests]: SecurityErrorTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T14:30:26.318-05:00  INFO 5628 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.SecurityErrorTests
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.156 s -- in com.monedasegura.decision.web.SecurityErrorTests
[INFO] 
[INFO] Results:
[INFO] 
[INFO] Tests run: 185, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] 
[INFO] --- jar:3.5.1:jar (default-jar) @ decision-service ---
[INFO] Building jar: C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\011-implement-post-session-events\target\decision-service-0.0.1-SNAPSHOT.jar
[INFO] 
[INFO] --- spring-boot:4.1.2:repackage (repackage) @ decision-service ---
[INFO] Loaded 50 auto-discovered prefixes for remote repository ow2-snapshot (prefixes-ow2-snapshot.txt)
[INFO] Replacing main artifact C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\011-implement-post-session-events\target\decision-service-0.0.1-SNAPSHOT.jar with repackaged archive, adding nested dependencies in BOOT-INF/.
[INFO] The original artifact has been renamed to C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\011-implement-post-session-events\target\decision-service-0.0.1-SNAPSHOT.jar.original
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
[INFO] Total time:  04:00 min
[INFO] Finished at: 2026-11-29T14:30:38-05:00
[INFO] ------------------------------------------------------------------------
```
