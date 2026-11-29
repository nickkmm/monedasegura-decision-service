GATE: PASS
COMMIT: 5cb5bb508e193e7a84d96c738dba1ac2a02e1968

## Summary
- checks.sh passed in 39s
- Protected paths: none changed
- Commit 5cb5bb5

## Protected paths
None changed.

## checks.sh
Exit 0 in 39s. Last 80 lines of checks.log:

```
2026-11-28T21:27:06.837-05:00  INFO 12352 --- [decision-service] [           main] c.m.decision.HealthEndpointTests         : Starting HealthEndpointTests using Java 21.0.13.1 with PID 12352 (started by nicol in C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\001-add-the-postgres-schema)
2026-11-28T21:27:06.839-05:00  INFO 12352 --- [decision-service] [           main] c.m.decision.HealthEndpointTests         : No active profile set, falling back to 1 default profile: "default"
2026-11-28T21:27:07.122-05:00  INFO 12352 --- [decision-service] [           main] .s.d.r.c.RepositoryConfigurationDelegate : Bootstrapping Spring Data JPA repositories in DEFAULT mode.
2026-11-28T21:27:07.161-05:00  INFO 12352 --- [decision-service] [           main] .s.d.r.c.RepositoryConfigurationDelegate : Finished Spring Data repository scanning in 36 ms. Found 15 JPA repository interfaces.
2026-11-28T21:27:07.432-05:00  INFO 12352 --- [decision-service] [           main] o.s.boot.tomcat.TomcatWebServer          : Tomcat initialized with port 0 (http)
2026-11-28T21:27:07.453-05:00  INFO 12352 --- [decision-service] [           main] o.apache.catalina.core.StandardService   : Starting service [Tomcat]
2026-11-28T21:27:07.453-05:00  INFO 12352 --- [decision-service] [           main] o.apache.catalina.core.StandardEngine    : Starting Servlet engine: [Apache Tomcat/11.0.27]
2026-11-28T21:27:07.535-05:00  INFO 12352 --- [decision-service] [           main] b.w.c.s.WebApplicationContextInitializer : Root WebApplicationContext: initialization completed in 694 ms
2026-11-28T21:27:07.646-05:00  INFO 12352 --- [decision-service] [           main] tc.postgres:16.6-alpine                  : Creating container for image: postgres:16.6-alpine
2026-11-28T21:27:09.185-05:00  INFO 12352 --- [decision-service] [           main] tc.postgres:16.6-alpine                  : Container postgres:16.6-alpine is starting: 68b5a3632038af4e9f06cc90ba65446582eca90996c85a5027151da08c238ef3
2026-11-28T21:27:14.723-05:00  INFO 12352 --- [decision-service] [           main] tc.postgres:16.6-alpine                  : Container postgres:16.6-alpine started in PT7.077666S
2026-11-28T21:27:14.724-05:00  INFO 12352 --- [decision-service] [           main] tc.postgres:16.6-alpine                  : Container is started (JDBC URL: jdbc:postgresql://localhost:63365/test?loggerLevel=OFF)
2026-11-28T21:27:14.872-05:00  INFO 12352 --- [decision-service] [           main] org.flywaydb.core.FlywayExecutor         : Database: jdbc:postgresql://localhost:63365/test?loggerLevel=OFF (PostgreSQL 16.6)
2026-11-28T21:27:14.896-05:00  INFO 12352 --- [decision-service] [           main] o.f.c.i.s.JdbcTableSchemaHistory         : Schema history table "public"."flyway_schema_history" does not exist yet
2026-11-28T21:27:14.897-05:00  INFO 12352 --- [decision-service] [           main] o.f.core.internal.command.DbValidate     : Successfully validated 2 migrations (execution time 00:00.007s)
2026-11-28T21:27:14.909-05:00  INFO 12352 --- [decision-service] [           main] o.f.c.i.s.JdbcTableSchemaHistory         : Creating Schema History table "public"."flyway_schema_history" ...
2026-11-28T21:27:14.942-05:00  INFO 12352 --- [decision-service] [           main] o.f.core.internal.command.DbMigrate      : Current version of schema "public": << Empty Schema >>
2026-11-28T21:27:14.952-05:00  INFO 12352 --- [decision-service] [           main] o.f.core.internal.command.DbMigrate      : Migrating schema "public" to version "1 - schema"
2026-11-28T21:27:15.063-05:00  INFO 12352 --- [decision-service] [           main] o.f.core.internal.command.DbMigrate      : Migrating schema "public" to version "2 - seed rbac and rules"
2026-11-28T21:27:15.086-05:00  INFO 12352 --- [decision-service] [           main] o.f.core.internal.command.DbMigrate      : Successfully applied 2 migrations to schema "public", now at version v2 (execution time 00:00.114s)
2026-11-28T21:27:15.110-05:00  INFO 12352 --- [decision-service] [           main] org.hibernate.orm.jpa                    : HHH008540: Processing PersistenceUnitInfo [name: default]
2026-11-28T21:27:15.141-05:00  INFO 12352 --- [decision-service] [           main] o.s.o.j.p.SpringPersistenceUnitInfo      : No LoadTimeWeaver setup: ignoring JPA class transformer
2026-11-28T21:27:15.142-05:00  INFO 12352 --- [decision-service] [           main] com.zaxxer.hikari.HikariDataSource       : HikariPool-2 - Starting...
2026-11-28T21:27:15.154-05:00  INFO 12352 --- [decision-service] [           main] com.zaxxer.hikari.pool.HikariPool        : HikariPool-2 - Added connection org.postgresql.jdbc.PgConnection@76db7ef0
2026-11-28T21:27:15.154-05:00  INFO 12352 --- [decision-service] [           main] com.zaxxer.hikari.HikariDataSource       : HikariPool-2 - Start completed.
2026-11-28T21:27:15.161-05:00  INFO 12352 --- [decision-service] [           main] org.hibernate.orm.connections.pooling    : HHH10001005: Database info:
	Database JDBC URL [jdbc:postgresql://localhost:63365/test?loggerLevel=OFF]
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
2026-11-28T21:27:15.330-05:00  INFO 12352 --- [decision-service] [           main] org.hibernate.orm.core                   : HHH000489: No JTA platform available (set 'hibernate.transaction.jta.platform' to enable JTA platform integration)
2026-11-28T21:27:15.368-05:00  INFO 12352 --- [decision-service] [           main] j.LocalContainerEntityManagerFactoryBean : Initialized JPA EntityManagerFactory for persistence unit 'default'
2026-11-28T21:27:15.634-05:00  INFO 12352 --- [decision-service] [           main] o.s.b.a.e.web.EndpointLinksResolver      : Exposing 2 endpoints beneath base path '/actuator'
2026-11-28T21:27:15.679-05:00  INFO 12352 --- [decision-service] [           main] o.s.boot.tomcat.TomcatWebServer          : Tomcat started on port 62777 (http) with context path '/api/v1'
2026-11-28T21:27:15.682-05:00  INFO 12352 --- [decision-service] [           main] c.m.decision.HealthEndpointTests         : Started HealthEndpointTests in 8.876 seconds (process running for 26.818)
2026-11-28T21:27:15.894-05:00  INFO 12352 --- [decision-service] [o-auto-1-exec-1] o.a.c.c.C.[.[localhost].[/api/v1]        : Initializing Spring DispatcherServlet 'dispatcherServlet'
2026-11-28T21:27:15.895-05:00  INFO 12352 --- [decision-service] [o-auto-1-exec-1] o.s.web.servlet.DispatcherServlet        : Initializing Servlet 'dispatcherServlet'
2026-11-28T21:27:15.896-05:00  INFO 12352 --- [decision-service] [o-auto-1-exec-1] o.s.web.servlet.DispatcherServlet        : Completed initialization in 1 ms
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 9.311 s -- in com.monedasegura.decision.HealthEndpointTests
[INFO] Running com.monedasegura.decision.PersistenceRepositoryTests
2026-11-28T21:27:16.085-05:00  INFO 12352 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.PersistenceRepositoryTests]: PersistenceRepositoryTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T21:27:16.093-05:00  INFO 12352 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.PersistenceRepositoryTests
2026-11-28T21:27:16.094-05:00  INFO 12352 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.PersistenceRepositoryTests]: PersistenceRepositoryTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T21:27:16.099-05:00  INFO 12352 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.PersistenceRepositoryTests
2026-11-28T21:27:16.706-05:00  WARN 12352 --- [decision-service] [           main] org.hibernate.orm.jdbc.error             : HHH000247: ErrorCode: 0, SQLState: 23505
2026-11-28T21:27:16.707-05:00  WARN 12352 --- [decision-service] [           main] org.hibernate.orm.jdbc.error             : ERROR: duplicate key value violates unique constraint "transaction_idempotency_key_key"
  Detail: Key (idempotency_key)=(tx-duplicate) already exists.
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.701 s -- in com.monedasegura.decision.PersistenceRepositoryTests
[INFO] Running com.monedasegura.decision.SchemaMigrationTests
2026-11-28T21:27:16.787-05:00  INFO 12352 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.SchemaMigrationTests]: SchemaMigrationTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T21:27:16.793-05:00  INFO 12352 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.SchemaMigrationTests
2026-11-28T21:27:16.795-05:00  INFO 12352 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.SchemaMigrationTests]: SchemaMigrationTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T21:27:16.800-05:00  INFO 12352 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.SchemaMigrationTests
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.075 s -- in com.monedasegura.decision.SchemaMigrationTests
[INFO] 
[INFO] Results:
[INFO] 
[INFO] Tests run: 10, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] 
[INFO] --- jar:3.5.1:jar (default-jar) @ decision-service ---
[INFO] Building jar: C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\001-add-the-postgres-schema\target\decision-service-0.0.1-SNAPSHOT.jar
[INFO] 
[INFO] --- spring-boot:4.1.2:repackage (repackage) @ decision-service ---
[INFO] Loaded 50 auto-discovered prefixes for remote repository ow2-snapshot (prefixes-ow2-snapshot.txt)
[INFO] Replacing main artifact C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\001-add-the-postgres-schema\target\decision-service-0.0.1-SNAPSHOT.jar with repackaged archive, adding nested dependencies in BOOT-INF/.
[INFO] The original artifact has been renamed to C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\001-add-the-postgres-schema\target\decision-service-0.0.1-SNAPSHOT.jar.original
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
[INFO] Total time:  35.815 s
[INFO] Finished at: 2026-11-28T21:27:20-05:00
[INFO] ------------------------------------------------------------------------
```
