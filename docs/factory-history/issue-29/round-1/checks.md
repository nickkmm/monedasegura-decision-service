GATE: PASS
COMMIT: 122df357ae4258ec3c19b3f67dc0ed5bafad3cfa

## Summary
- checks.sh passed in 61s
- Protected paths: none changed
- Commit 122df35

## Protected paths
None changed.

## checks.sh
Exit 0 in 61s. Last 80 lines of checks.log:

```
2026-11-28T22:50:09.148-05:00  INFO 14592 --- [decision-service] [           main] org.hibernate.orm.jpa                    : HHH008540: Processing PersistenceUnitInfo [name: default]
2026-11-28T22:50:09.185-05:00  INFO 14592 --- [decision-service] [           main] o.s.o.j.p.SpringPersistenceUnitInfo      : No LoadTimeWeaver setup: ignoring JPA class transformer
2026-11-28T22:50:09.185-05:00  INFO 14592 --- [decision-service] [           main] com.zaxxer.hikari.HikariDataSource       : HikariPool-4 - Starting...
2026-11-28T22:50:09.199-05:00  INFO 14592 --- [decision-service] [           main] com.zaxxer.hikari.pool.HikariPool        : HikariPool-4 - Added connection org.postgresql.jdbc.PgConnection@32bff878
2026-11-28T22:50:09.199-05:00  INFO 14592 --- [decision-service] [           main] com.zaxxer.hikari.HikariDataSource       : HikariPool-4 - Start completed.
2026-11-28T22:50:09.207-05:00  INFO 14592 --- [decision-service] [           main] org.hibernate.orm.connections.pooling    : HHH10001005: Database info:
	Database JDBC URL [jdbc:postgresql://localhost:49920/test?loggerLevel=OFF]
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
2026-11-28T22:50:09.345-05:00  INFO 14592 --- [decision-service] [           main] org.hibernate.orm.core                   : HHH000489: No JTA platform available (set 'hibernate.transaction.jta.platform' to enable JTA platform integration)
2026-11-28T22:50:09.380-05:00  INFO 14592 --- [decision-service] [           main] j.LocalContainerEntityManagerFactoryBean : Initialized JPA EntityManagerFactory for persistence unit 'default'
2026-11-28T22:50:09.856-05:00  INFO 14592 --- [decision-service] [           main] o.s.b.t.m.w.SpringBootMockServletContext : Initializing Spring TestDispatcherServlet ''
2026-11-28T22:50:09.856-05:00  INFO 14592 --- [decision-service] [           main] o.s.t.web.servlet.TestDispatcherServlet  : Initializing Servlet ''
2026-11-28T22:50:09.865-05:00  INFO 14592 --- [decision-service] [           main] o.s.b.a.e.web.EndpointLinksResolver      : Exposing 2 endpoints beneath base path '/actuator'
2026-11-28T22:50:09.877-05:00  INFO 14592 --- [decision-service] [           main] o.s.t.web.servlet.TestDispatcherServlet  : Completed initialization in 21 ms
2026-11-28T22:50:09.924-05:00  INFO 14592 --- [decision-service] [           main] c.m.decision.rbac.AuthControllerTests    : Started AuthControllerTests in 9.037 seconds (process running for 44.566)
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 9.982 s -- in com.monedasegura.decision.rbac.AuthControllerTests
[INFO] Running com.monedasegura.decision.rbac.DemoUserSeederTests
2026-11-28T22:50:10.837-05:00  INFO 14592 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.rbac.DemoUserSeederTests]: DemoUserSeederTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:50:10.845-05:00  INFO 14592 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.rbac.DemoUserSeederTests
2026-11-28T22:50:10.847-05:00  INFO 14592 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.rbac.DemoUserSeederTests]: DemoUserSeederTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:50:10.855-05:00  INFO 14592 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.rbac.DemoUserSeederTests
2026-11-28T22:50:11.326-05:00  INFO 14592 --- [decision-service] [           main] c.m.decision.rbac.DemoUserSeeder         : Demo users: created 6
2026-11-28T22:50:11.720-05:00  INFO 14592 --- [decision-service] [           main] c.m.decision.rbac.DemoUserSeeder         : Demo users: created 0
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.889 s -- in com.monedasegura.decision.rbac.DemoUserSeederTests
[INFO] Running com.monedasegura.decision.rbac.MeControllerTests
2026-11-28T22:50:11.726-05:00  INFO 14592 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.rbac.MeControllerTests]: MeControllerTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:50:11.732-05:00  INFO 14592 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.rbac.MeControllerTests
2026-11-28T22:50:11.732-05:00  INFO 14592 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.rbac.MeControllerTests]: MeControllerTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:50:11.736-05:00  INFO 14592 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.rbac.MeControllerTests
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.346 s -- in com.monedasegura.decision.rbac.MeControllerTests
[INFO] Running com.monedasegura.decision.SchemaMigrationTests
2026-11-28T22:50:12.073-05:00  INFO 14592 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.SchemaMigrationTests]: SchemaMigrationTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:50:12.078-05:00  INFO 14592 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.SchemaMigrationTests
2026-11-28T22:50:12.079-05:00  INFO 14592 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.SchemaMigrationTests]: SchemaMigrationTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:50:12.083-05:00  INFO 14592 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.SchemaMigrationTests
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.056 s -- in com.monedasegura.decision.SchemaMigrationTests
[INFO] Running com.monedasegura.decision.security.JwtSecretValidationTests
2026-11-28T22:50:12.165-05:00  WARN 14592 --- [decision-service] [           main] s.c.a.AnnotationConfigApplicationContext : Exception encountered during context initialization - cancelling refresh attempt: org.springframework.beans.factory.UnsatisfiedDependencyException: Error creating bean with name 'jwtEncoder' defined in com.monedasegura.decision.security.JwtConfiguration: Unsatisfied dependency expressed through method 'jwtEncoder' parameter 0: Error creating bean with name 'security.jwt-com.monedasegura.decision.security.JwtProperties': Could not bind properties to 'JwtProperties' : prefix=security.jwt, ignoreInvalidFields=false, ignoreUnknownFields=true
2026-11-28T22:50:12.171-05:00  WARN 14592 --- [decision-service] [           main] s.c.a.AnnotationConfigApplicationContext : Exception encountered during context initialization - cancelling refresh attempt: org.springframework.beans.factory.UnsatisfiedDependencyException: Error creating bean with name 'jwtEncoder' defined in com.monedasegura.decision.security.JwtConfiguration: Unsatisfied dependency expressed through method 'jwtEncoder' parameter 0: Error creating bean with name 'security.jwt-com.monedasegura.decision.security.JwtProperties': Could not bind properties to 'JwtProperties' : prefix=security.jwt, ignoreInvalidFields=false, ignoreUnknownFields=true
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.041 s -- in com.monedasegura.decision.security.JwtSecretValidationTests
[INFO] Running com.monedasegura.decision.web.ErrorHandlingTests
2026-11-28T22:50:12.175-05:00  INFO 14592 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.ErrorHandlingTests]: ErrorHandlingTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:50:12.196-05:00  INFO 14592 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.ErrorHandlingTests
2026-11-28T22:50:12.197-05:00  INFO 14592 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.ErrorHandlingTests]: ErrorHandlingTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:50:12.203-05:00  INFO 14592 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.ErrorHandlingTests
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.782 s -- in com.monedasegura.decision.web.ErrorHandlingTests
[INFO] Running com.monedasegura.decision.web.SecurityErrorTests
2026-11-28T22:50:12.957-05:00  INFO 14592 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.SecurityErrorTests]: SecurityErrorTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:50:12.961-05:00  INFO 14592 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.SecurityErrorTests
2026-11-28T22:50:12.962-05:00  INFO 14592 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.SecurityErrorTests]: SecurityErrorTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:50:12.965-05:00  INFO 14592 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.SecurityErrorTests
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.168 s -- in com.monedasegura.decision.web.SecurityErrorTests
[INFO] 
[INFO] Results:
[INFO] 
[INFO] Tests run: 57, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] 
[INFO] --- jar:3.5.1:jar (default-jar) @ decision-service ---
[INFO] Building jar: C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\006-serve-the-feature-catalog\target\decision-service-0.0.1-SNAPSHOT.jar
[INFO] 
[INFO] --- spring-boot:4.1.2:repackage (repackage) @ decision-service ---
[INFO] Loaded 50 auto-discovered prefixes for remote repository ow2-snapshot (prefixes-ow2-snapshot.txt)
[INFO] Replacing main artifact C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\006-serve-the-feature-catalog\target\decision-service-0.0.1-SNAPSHOT.jar with repackaged archive, adding nested dependencies in BOOT-INF/.
[INFO] The original artifact has been renamed to C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\006-serve-the-feature-catalog\target\decision-service-0.0.1-SNAPSHOT.jar.original
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
[INFO] Total time:  57.696 s
[INFO] Finished at: 2026-11-28T22:50:18-05:00
[INFO] ------------------------------------------------------------------------
```
