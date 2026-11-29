GATE: PASS
COMMIT: 49c99a86e1d813807eec66fafc7457a271e3fc97

## Summary
- checks.sh passed in 64s
- Protected paths: none changed
- Commit 49c99a8

## Protected paths
None changed.

## checks.sh
Exit 0 in 64s. Last 80 lines of checks.log:

```
	Isolation level: READ_COMMITTED [default READ_COMMITTED]
	JDBC fetch size: none
	Pool: DataSourceConnectionProvider
	Minimum pool size: undefined/unknown
	Maximum pool size: undefined/unknown
2026-11-28T22:59:19.937-05:00  INFO 25396 --- [decision-service] [           main] org.hibernate.orm.core                   : HHH000489: No JTA platform available (set 'hibernate.transaction.jta.platform' to enable JTA platform integration)
2026-11-28T22:59:19.964-05:00  INFO 25396 --- [decision-service] [           main] j.LocalContainerEntityManagerFactoryBean : Initialized JPA EntityManagerFactory for persistence unit 'default'
2026-11-28T22:59:20.339-05:00  INFO 25396 --- [decision-service] [           main] o.s.b.t.m.w.SpringBootMockServletContext : Initializing Spring TestDispatcherServlet ''
2026-11-28T22:59:20.339-05:00  INFO 25396 --- [decision-service] [           main] o.s.t.web.servlet.TestDispatcherServlet  : Initializing Servlet ''
2026-11-28T22:59:20.344-05:00  INFO 25396 --- [decision-service] [           main] o.s.b.a.e.web.EndpointLinksResolver      : Exposing 2 endpoints beneath base path '/actuator'
2026-11-28T22:59:20.349-05:00  INFO 25396 --- [decision-service] [           main] o.s.t.web.servlet.TestDispatcherServlet  : Completed initialization in 10 ms
2026-11-28T22:59:20.374-05:00  INFO 25396 --- [decision-service] [           main] c.m.decision.rbac.AuthControllerTests    : Started AuthControllerTests in 23.954 seconds (process running for 46.538)
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 24.85 s -- in com.monedasegura.decision.rbac.AuthControllerTests
[INFO] Running com.monedasegura.decision.rbac.DemoUserSeederTests
2026-11-28T22:59:21.238-05:00  INFO 25396 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.rbac.DemoUserSeederTests]: DemoUserSeederTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:59:21.244-05:00  INFO 25396 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.rbac.DemoUserSeederTests
2026-11-28T22:59:21.244-05:00  INFO 25396 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.rbac.DemoUserSeederTests]: DemoUserSeederTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:59:21.248-05:00  INFO 25396 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.rbac.DemoUserSeederTests
2026-11-28T22:59:21.664-05:00  INFO 25396 --- [decision-service] [           main] c.m.decision.rbac.DemoUserSeeder         : Demo users: created 6
2026-11-28T22:59:22.056-05:00  INFO 25396 --- [decision-service] [           main] c.m.decision.rbac.DemoUserSeeder         : Demo users: created 0
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.825 s -- in com.monedasegura.decision.rbac.DemoUserSeederTests
[INFO] Running com.monedasegura.decision.rbac.MeControllerTests
2026-11-28T22:59:22.063-05:00  INFO 25396 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.rbac.MeControllerTests]: MeControllerTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:59:22.067-05:00  INFO 25396 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.rbac.MeControllerTests
2026-11-28T22:59:22.067-05:00  INFO 25396 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.rbac.MeControllerTests]: MeControllerTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:59:22.071-05:00  INFO 25396 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.rbac.MeControllerTests
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.353 s -- in com.monedasegura.decision.rbac.MeControllerTests
[INFO] Running com.monedasegura.decision.rule.ActiveRuleCacheTests
2026-11-28T22:59:22.416-05:00  INFO 25396 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.rule.ActiveRuleCacheTests]: ActiveRuleCacheTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:59:22.438-05:00  INFO 25396 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.rule.ActiveRuleCacheTests
2026-11-28T22:59:22.439-05:00  INFO 25396 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.rule.ActiveRuleCacheTests]: ActiveRuleCacheTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:59:22.443-05:00  INFO 25396 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.rule.ActiveRuleCacheTests
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.083 s -- in com.monedasegura.decision.rule.ActiveRuleCacheTests
[INFO] Running com.monedasegura.decision.rule.ConditionValidatorTests
[INFO] Tests run: 12, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.013 s -- in com.monedasegura.decision.rule.ConditionValidatorTests
[INFO] Running com.monedasegura.decision.rule.RuleEvaluatorTests
[INFO] Tests run: 34, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.076 s -- in com.monedasegura.decision.rule.RuleEvaluatorTests
[INFO] Running com.monedasegura.decision.rule.SeverityTests
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.003 s -- in com.monedasegura.decision.rule.SeverityTests
[INFO] Running com.monedasegura.decision.SchemaMigrationTests
2026-11-28T22:59:22.596-05:00  INFO 25396 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.SchemaMigrationTests]: SchemaMigrationTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:59:22.601-05:00  INFO 25396 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.SchemaMigrationTests
2026-11-28T22:59:22.602-05:00  INFO 25396 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.SchemaMigrationTests]: SchemaMigrationTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:59:22.608-05:00  INFO 25396 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.SchemaMigrationTests
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.056 s -- in com.monedasegura.decision.SchemaMigrationTests
[INFO] Running com.monedasegura.decision.security.JwtSecretValidationTests
2026-11-28T22:59:22.685-05:00  WARN 25396 --- [decision-service] [           main] s.c.a.AnnotationConfigApplicationContext : Exception encountered during context initialization - cancelling refresh attempt: org.springframework.beans.factory.UnsatisfiedDependencyException: Error creating bean with name 'jwtEncoder' defined in com.monedasegura.decision.security.JwtConfiguration: Unsatisfied dependency expressed through method 'jwtEncoder' parameter 0: Error creating bean with name 'security.jwt-com.monedasegura.decision.security.JwtProperties': Could not bind properties to 'JwtProperties' : prefix=security.jwt, ignoreInvalidFields=false, ignoreUnknownFields=true
2026-11-28T22:59:22.691-05:00  WARN 25396 --- [decision-service] [           main] s.c.a.AnnotationConfigApplicationContext : Exception encountered during context initialization - cancelling refresh attempt: org.springframework.beans.factory.UnsatisfiedDependencyException: Error creating bean with name 'jwtEncoder' defined in com.monedasegura.decision.security.JwtConfiguration: Unsatisfied dependency expressed through method 'jwtEncoder' parameter 0: Error creating bean with name 'security.jwt-com.monedasegura.decision.security.JwtProperties': Could not bind properties to 'JwtProperties' : prefix=security.jwt, ignoreInvalidFields=false, ignoreUnknownFields=true
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.039 s -- in com.monedasegura.decision.security.JwtSecretValidationTests
[INFO] Running com.monedasegura.decision.web.ErrorHandlingTests
2026-11-28T22:59:22.694-05:00  INFO 25396 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.ErrorHandlingTests]: ErrorHandlingTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:59:22.718-05:00  INFO 25396 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.ErrorHandlingTests
2026-11-28T22:59:22.719-05:00  INFO 25396 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.ErrorHandlingTests]: ErrorHandlingTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:59:22.725-05:00  INFO 25396 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.ErrorHandlingTests
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.706 s -- in com.monedasegura.decision.web.ErrorHandlingTests
[INFO] Running com.monedasegura.decision.web.SecurityErrorTests
2026-11-28T22:59:23.400-05:00  INFO 25396 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.SecurityErrorTests]: SecurityErrorTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:59:23.405-05:00  INFO 25396 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.SecurityErrorTests
2026-11-28T22:59:23.406-05:00  INFO 25396 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.SecurityErrorTests]: SecurityErrorTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-28T22:59:23.410-05:00  INFO 25396 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.SecurityErrorTests
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.201 s -- in com.monedasegura.decision.web.SecurityErrorTests
[INFO] 
[INFO] Results:
[INFO] 
[INFO] Tests run: 103, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] 
[INFO] --- jar:3.5.1:jar (default-jar) @ decision-service ---
[INFO] Building jar: C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\004-add-the-rule-engine\target\decision-service-0.0.1-SNAPSHOT.jar
[INFO] 
[INFO] --- spring-boot:4.1.2:repackage (repackage) @ decision-service ---
[INFO] Loaded 50 auto-discovered prefixes for remote repository ow2-snapshot (prefixes-ow2-snapshot.txt)
[INFO] Replacing main artifact C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\004-add-the-rule-engine\target\decision-service-0.0.1-SNAPSHOT.jar with repackaged archive, adding nested dependencies in BOOT-INF/.
[INFO] The original artifact has been renamed to C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\004-add-the-rule-engine\target\decision-service-0.0.1-SNAPSHOT.jar.original
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
[INFO] Total time:  01:01 min
[INFO] Finished at: 2026-11-28T22:59:26-05:00
[INFO] ------------------------------------------------------------------------
```
