GATE: PASS
COMMIT: 1ebe1151372c371a0932d48e8221a43ef6237ed7

## Summary
- checks.sh passed in 249s
- Protected paths: none changed
- Commit 1ebe115

## Protected paths
None changed.

## checks.sh
Exit 0 in 249s. Last 80 lines of checks.log:

```
( ( )\___ | '_ | '_| | '_ \/ _` | \ \ \ \
 \\/  ___)| |_)| | | | | || (_| |  ) ) ) )
  '  |____| .__|_| |_|_| |_\__, | / / / /
 =========|_|==============|___/=/_/_/_/

 :: Spring Boot ::                (v4.1.2)

2026-11-29T02:16:40.259-05:00  INFO 528 --- [decision-service] [           main] c.m.d.t.TransactionIngestionTests        : Starting TransactionIngestionTests using Java 21.0.13.1 with PID 528 (started by nicol in C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\008-add-the-rules-api)
2026-11-29T02:16:40.259-05:00  INFO 528 --- [decision-service] [           main] c.m.d.t.TransactionIngestionTests        : No active profile set, falling back to 1 default profile: "default"
2026-11-29T02:16:40.630-05:00  INFO 528 --- [decision-service] [           main] .s.d.r.c.RepositoryConfigurationDelegate : Bootstrapping Spring Data JPA repositories in DEFAULT mode.
2026-11-29T02:16:40.698-05:00  INFO 528 --- [decision-service] [           main] .s.d.r.c.RepositoryConfigurationDelegate : Finished Spring Data repository scanning in 65 ms. Found 15 JPA repository interfaces.
2026-11-29T02:16:40.793-05:00  INFO 528 --- [decision-service] [           main] tc.postgres:16.6-alpine                  : Creating container for image: postgres:16.6-alpine
2026-11-29T02:16:41.015-05:00  INFO 528 --- [decision-service] [           main] tc.postgres:16.6-alpine                  : Container postgres:16.6-alpine is starting: 08892e20d7ea7856d496a71c271e55a63e2d31119075ac191b0a3611b45668ab
2026-11-29T02:16:52.384-05:00  INFO 528 --- [decision-service] [           main] tc.postgres:16.6-alpine                  : Container postgres:16.6-alpine started in PT11.5913582S
2026-11-29T02:16:52.385-05:00  INFO 528 --- [decision-service] [           main] tc.postgres:16.6-alpine                  : Container is started (JDBC URL: jdbc:postgresql://localhost:58644/test?loggerLevel=OFF)
2026-11-29T02:16:52.483-05:00  INFO 528 --- [decision-service] [           main] org.flywaydb.core.FlywayExecutor         : Database: jdbc:postgresql://localhost:58644/test?loggerLevel=OFF (PostgreSQL 16.6)
2026-11-29T02:16:52.505-05:00  INFO 528 --- [decision-service] [           main] o.f.c.i.s.JdbcTableSchemaHistory         : Schema history table "public"."flyway_schema_history" does not exist yet
2026-11-29T02:16:52.506-05:00  INFO 528 --- [decision-service] [           main] o.f.core.internal.command.DbValidate     : Successfully validated 2 migrations (execution time 00:00.006s)
2026-11-29T02:16:52.519-05:00  INFO 528 --- [decision-service] [           main] o.f.c.i.s.JdbcTableSchemaHistory         : Creating Schema History table "public"."flyway_schema_history" ...
2026-11-29T02:16:52.558-05:00  INFO 528 --- [decision-service] [           main] o.f.core.internal.command.DbMigrate      : Current version of schema "public": << Empty Schema >>
2026-11-29T02:16:52.564-05:00  INFO 528 --- [decision-service] [           main] o.f.core.internal.command.DbMigrate      : Migrating schema "public" to version "1 - schema"
2026-11-29T02:16:52.704-05:00  INFO 528 --- [decision-service] [           main] o.f.core.internal.command.DbMigrate      : Migrating schema "public" to version "2 - seed rbac and rules"
2026-11-29T02:16:52.725-05:00  INFO 528 --- [decision-service] [           main] o.f.core.internal.command.DbMigrate      : Successfully applied 2 migrations to schema "public", now at version v2 (execution time 00:00.100s)
2026-11-29T02:16:52.744-05:00  INFO 528 --- [decision-service] [           main] org.hibernate.orm.jpa                    : HHH008540: Processing PersistenceUnitInfo [name: default]
2026-11-29T02:16:52.766-05:00  INFO 528 --- [decision-service] [           main] o.s.o.j.p.SpringPersistenceUnitInfo      : No LoadTimeWeaver setup: ignoring JPA class transformer
2026-11-29T02:16:52.767-05:00  INFO 528 --- [decision-service] [           main] com.zaxxer.hikari.HikariDataSource       : HikariPool-8 - Starting...
2026-11-29T02:16:52.778-05:00  INFO 528 --- [decision-service] [           main] com.zaxxer.hikari.pool.HikariPool        : HikariPool-8 - Added connection org.postgresql.jdbc.PgConnection@3c060ac0
2026-11-29T02:16:52.778-05:00  INFO 528 --- [decision-service] [           main] com.zaxxer.hikari.HikariDataSource       : HikariPool-8 - Start completed.
2026-11-29T02:16:52.785-05:00  INFO 528 --- [decision-service] [           main] org.hibernate.orm.connections.pooling    : HHH10001005: Database info:
	Database JDBC URL [jdbc:postgresql://localhost:58644/test?loggerLevel=OFF]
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
2026-11-29T02:16:52.925-05:00  INFO 528 --- [decision-service] [           main] org.hibernate.orm.core                   : HHH000489: No JTA platform available (set 'hibernate.transaction.jta.platform' to enable JTA platform integration)
2026-11-29T02:16:52.960-05:00  INFO 528 --- [decision-service] [           main] j.LocalContainerEntityManagerFactoryBean : Initialized JPA EntityManagerFactory for persistence unit 'default'
2026-11-29T02:16:53.531-05:00  INFO 528 --- [decision-service] [           main] o.s.b.t.m.w.SpringBootMockServletContext : Initializing Spring TestDispatcherServlet ''
2026-11-29T02:16:53.531-05:00  INFO 528 --- [decision-service] [           main] o.s.t.web.servlet.TestDispatcherServlet  : Initializing Servlet ''
2026-11-29T02:16:53.537-05:00  INFO 528 --- [decision-service] [           main] o.s.b.a.e.web.EndpointLinksResolver      : Exposing 2 endpoints beneath base path '/actuator'
2026-11-29T02:16:53.546-05:00  INFO 528 --- [decision-service] [           main] o.s.t.web.servlet.TestDispatcherServlet  : Completed initialization in 15 ms
2026-11-29T02:16:53.614-05:00  INFO 528 --- [decision-service] [           main] c.m.d.t.TransactionIngestionTests        : Started TransactionIngestionTests in 13.379 seconds (process running for 220.931)
2026-11-29T02:16:55.187-05:00  WARN 528 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction dcee22b1-9d16-41d5-9def-a8ad099d60f8 (NO_MODEL): org.springframework.web.client.HttpServerErrorException$ServiceUnavailable
[INFO] Tests run: 13, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 15.86 s -- in com.monedasegura.decision.transaction.TransactionIngestionTests
[INFO] Running com.monedasegura.decision.web.ErrorHandlingTests
2026-11-29T02:16:56.071-05:00  INFO 528 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.ErrorHandlingTests]: ErrorHandlingTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T02:16:56.092-05:00  INFO 528 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.ErrorHandlingTests
2026-11-29T02:16:56.093-05:00  INFO 528 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.ErrorHandlingTests]: ErrorHandlingTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T02:16:56.098-05:00  INFO 528 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.ErrorHandlingTests
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.716 s -- in com.monedasegura.decision.web.ErrorHandlingTests
[INFO] Running com.monedasegura.decision.web.SecurityErrorTests
2026-11-29T02:16:56.787-05:00  INFO 528 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.SecurityErrorTests]: SecurityErrorTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T02:16:56.792-05:00  INFO 528 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.SecurityErrorTests
2026-11-29T02:16:56.793-05:00  INFO 528 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.SecurityErrorTests]: SecurityErrorTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T02:16:56.797-05:00  INFO 528 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.SecurityErrorTests
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.185 s -- in com.monedasegura.decision.web.SecurityErrorTests
[INFO] 
[INFO] Results:
[INFO] 
[INFO] Tests run: 172, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] 
[INFO] --- jar:3.5.1:jar (default-jar) @ decision-service ---
[INFO] Building jar: C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\008-add-the-rules-api\target\decision-service-0.0.1-SNAPSHOT.jar
[INFO] 
[INFO] --- spring-boot:4.1.2:repackage (repackage) @ decision-service ---
[INFO] Loaded 50 auto-discovered prefixes for remote repository ow2-snapshot (prefixes-ow2-snapshot.txt)
[INFO] Replacing main artifact C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\008-add-the-rules-api\target\decision-service-0.0.1-SNAPSHOT.jar with repackaged archive, adding nested dependencies in BOOT-INF/.
[INFO] The original artifact has been renamed to C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\008-add-the-rules-api\target\decision-service-0.0.1-SNAPSHOT.jar.original
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
[INFO] Total time:  04:06 min
[INFO] Finished at: 2026-11-29T02:17:11-05:00
[INFO] ------------------------------------------------------------------------
```
