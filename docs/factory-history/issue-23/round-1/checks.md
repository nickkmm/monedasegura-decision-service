GATE: PASS
COMMIT: b1bcb0eea4d5a735838f4970ec5e1650e6f26e93

## Summary
- checks.sh passed in 529s
- Protected paths: none changed
- Commit b1bcb0e

## Protected paths
None changed.

## checks.sh
Exit 0 in 529s. Last 80 lines of checks.log:

```
	ssl.truststore.certificates = null
	ssl.truststore.location = null
	ssl.truststore.password = null
	ssl.truststore.type = JKS
	transaction.timeout.ms = 60000
	transaction.two.phase.commit.enable = false
	transactional.id = null
	value.serializer = class org.springframework.kafka.support.serializer.JacksonJsonSerializer

2026-11-29T21:51:04.269-05:00  INFO 11176 --- [decision-service] [         task-2] o.a.k.c.t.i.KafkaMetricsCollector        : initializing Kafka metrics collector
2026-11-29T21:51:04.271-05:00  INFO 11176 --- [decision-service] [         task-2] o.a.k.clients.producer.KafkaProducer     : [Producer clientId=decision-service-producer-1] Instantiated an idempotent producer.
2026-11-29T21:51:04.280-05:00  INFO 11176 --- [decision-service] [         task-2] o.a.kafka.common.utils.AppInfoParser     : Kafka version: 4.2.2
2026-11-29T21:51:04.280-05:00  INFO 11176 --- [decision-service] [         task-2] o.a.kafka.common.utils.AppInfoParser     : Kafka commitId: c5e942859576203e
2026-11-29T21:51:04.280-05:00  INFO 11176 --- [decision-service] [         task-2] o.a.kafka.common.utils.AppInfoParser     : Kafka startTimeMs: 1796007064280
2026-11-29T21:51:04.294-05:00  INFO 11176 --- [decision-service] [vice-producer-1] org.apache.kafka.clients.Metadata        : [Producer clientId=decision-service-producer-1] Cluster ID: 4L6g3nShT-eMCtK--X86sw
2026-11-29T21:51:04.294-05:00  INFO 11176 --- [decision-service] [vice-producer-1] o.a.k.c.p.internals.TransactionManager   : [Producer clientId=decision-service-producer-1] ProducerId set to 8 with epoch 0
2026-11-29T21:51:05.164-05:00  WARN 11176 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction e54f4b1f-ede2-405d-915e-c84417ed4e92 (NO_MODEL): org.springframework.web.client.HttpServerErrorException$ServiceUnavailable
[INFO] Tests run: 13, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 23.64 s -- in com.monedasegura.decision.transaction.TransactionIngestionTests
[INFO] Running com.monedasegura.decision.web.ErrorHandlingTests
2026-11-29T21:51:05.859-05:00  INFO 11176 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.ErrorHandlingTests]: ErrorHandlingTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T21:51:05.882-05:00  INFO 11176 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.ErrorHandlingTests
2026-11-29T21:51:05.883-05:00  INFO 11176 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.ErrorHandlingTests]: ErrorHandlingTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T21:51:05.890-05:00  INFO 11176 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.ErrorHandlingTests
2026-11-29T21:51:05.894-05:00  INFO 11176 --- [decision-service] [           main] o.a.k.clients.producer.KafkaProducer     : [Producer clientId=decision-service-producer-1] Closing the Kafka producer with timeoutMillis = 30000 ms.
2026-11-29T21:51:05.902-05:00  INFO 11176 --- [decision-service] [           main] o.apache.kafka.common.metrics.Metrics    : Metrics scheduler closed
2026-11-29T21:51:05.902-05:00  INFO 11176 --- [decision-service] [           main] o.apache.kafka.common.metrics.Metrics    : Closing reporter org.apache.kafka.common.metrics.JmxReporter
2026-11-29T21:51:05.902-05:00  INFO 11176 --- [decision-service] [           main] o.apache.kafka.common.metrics.Metrics    : Closing reporter org.apache.kafka.common.telemetry.internals.ClientTelemetryReporter
2026-11-29T21:51:05.902-05:00  INFO 11176 --- [decision-service] [           main] o.apache.kafka.common.metrics.Metrics    : Metrics reporters closed
2026-11-29T21:51:05.903-05:00  INFO 11176 --- [decision-service] [           main] o.a.kafka.common.utils.AppInfoParser     : App info kafka.producer for decision-service-producer-1 unregistered
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.676 s -- in com.monedasegura.decision.web.ErrorHandlingTests
[INFO] Running com.monedasegura.decision.web.SecurityErrorTests
2026-11-29T21:51:06.537-05:00  INFO 11176 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.SecurityErrorTests]: SecurityErrorTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T21:51:06.542-05:00  INFO 11176 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.SecurityErrorTests
2026-11-29T21:51:06.542-05:00  INFO 11176 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.SecurityErrorTests]: SecurityErrorTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T21:51:06.547-05:00  INFO 11176 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.SecurityErrorTests
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.170 s -- in com.monedasegura.decision.web.SecurityErrorTests
2026-11-29T21:51:06.727-05:00  INFO 11176 --- [decision-service] [ionShutdownHook] j.LocalContainerEntityManagerFactoryBean : Closing JPA EntityManagerFactory for persistence unit 'default'
2026-11-29T21:51:06.727-05:00  INFO 11176 --- [decision-service] [ionShutdownHook] com.zaxxer.hikari.HikariDataSource       : HikariPool-1 - Shutdown initiated...
2026-11-29T21:51:06.730-05:00  INFO 11176 --- [decision-service] [ionShutdownHook] com.zaxxer.hikari.HikariDataSource       : HikariPool-1 - Shutdown completed.
2026-11-29T21:51:09.675-05:00  INFO 11176 --- [decision-service] [ionShutdownHook] j.LocalContainerEntityManagerFactoryBean : Closing JPA EntityManagerFactory for persistence unit 'default'
2026-11-29T21:51:09.675-05:00  INFO 11176 --- [decision-service] [ionShutdownHook] com.zaxxer.hikari.HikariDataSource       : HikariPool-2 - Shutdown initiated...
2026-11-29T21:51:09.678-05:00  INFO 11176 --- [decision-service] [ionShutdownHook] com.zaxxer.hikari.HikariDataSource       : HikariPool-2 - Shutdown completed.
2026-11-29T21:51:11.362-05:00  INFO 11176 --- [decision-service] [ionShutdownHook] j.LocalContainerEntityManagerFactoryBean : Closing JPA EntityManagerFactory for persistence unit 'default'
2026-11-29T21:51:11.364-05:00  INFO 11176 --- [decision-service] [ionShutdownHook] com.zaxxer.hikari.HikariDataSource       : HikariPool-3 - Shutdown initiated...
2026-11-29T21:51:11.367-05:00  INFO 11176 --- [decision-service] [ionShutdownHook] com.zaxxer.hikari.HikariDataSource       : HikariPool-3 - Shutdown completed.
2026-11-29T21:51:13.449-05:00  INFO 11176 --- [decision-service] [ionShutdownHook] j.LocalContainerEntityManagerFactoryBean : Closing JPA EntityManagerFactory for persistence unit 'default'
2026-11-29T21:51:13.449-05:00  INFO 11176 --- [decision-service] [ionShutdownHook] com.zaxxer.hikari.HikariDataSource       : HikariPool-4 - Shutdown initiated...
2026-11-29T21:51:13.452-05:00  INFO 11176 --- [decision-service] [ionShutdownHook] com.zaxxer.hikari.HikariDataSource       : HikariPool-4 - Shutdown completed.
2026-11-29T21:51:15.601-05:00  INFO 11176 --- [decision-service] [ionShutdownHook] j.LocalContainerEntityManagerFactoryBean : Closing JPA EntityManagerFactory for persistence unit 'default'
2026-11-29T21:51:15.601-05:00  INFO 11176 --- [decision-service] [ionShutdownHook] com.zaxxer.hikari.HikariDataSource       : HikariPool-5 - Shutdown initiated...
2026-11-29T21:51:15.603-05:00  INFO 11176 --- [decision-service] [ionShutdownHook] com.zaxxer.hikari.HikariDataSource       : HikariPool-5 - Shutdown completed.
2026-11-29T21:51:17.535-05:00  INFO 11176 --- [decision-service] [ionShutdownHook] j.LocalContainerEntityManagerFactoryBean : Closing JPA EntityManagerFactory for persistence unit 'default'
2026-11-29T21:51:17.536-05:00  INFO 11176 --- [decision-service] [ionShutdownHook] com.zaxxer.hikari.HikariDataSource       : HikariPool-6 - Shutdown initiated...
2026-11-29T21:51:17.538-05:00  INFO 11176 --- [decision-service] [ionShutdownHook] com.zaxxer.hikari.HikariDataSource       : HikariPool-6 - Shutdown completed.
2026-11-29T21:51:19.762-05:00  INFO 11176 --- [decision-service] [ionShutdownHook] j.LocalContainerEntityManagerFactoryBean : Closing JPA EntityManagerFactory for persistence unit 'default'
2026-11-29T21:51:19.763-05:00  INFO 11176 --- [decision-service] [ionShutdownHook] com.zaxxer.hikari.HikariDataSource       : HikariPool-7 - Shutdown initiated...
2026-11-29T21:51:19.765-05:00  INFO 11176 --- [decision-service] [ionShutdownHook] com.zaxxer.hikari.HikariDataSource       : HikariPool-7 - Shutdown completed.
2026-11-29T21:51:28.228-05:00  INFO 11176 --- [decision-service] [ionShutdownHook] j.LocalContainerEntityManagerFactoryBean : Closing JPA EntityManagerFactory for persistence unit 'default'
2026-11-29T21:51:28.228-05:00  INFO 11176 --- [decision-service] [ionShutdownHook] com.zaxxer.hikari.HikariDataSource       : HikariPool-8 - Shutdown initiated...
2026-11-29T21:51:28.229-05:00  INFO 11176 --- [decision-service] [ionShutdownHook] com.zaxxer.hikari.HikariDataSource       : HikariPool-8 - Shutdown completed.
[ERROR] Surefire is going to kill self fork JVM. The exit has elapsed 30 seconds after System.exit(0).
[INFO] 
[INFO] Results:
[INFO] 
[INFO] Tests run: 290, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] 
[INFO] --- jar:3.5.1:jar (default-jar) @ decision-service ---
[INFO] Building jar: C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\018-add-the-dashboard-metrics\target\decision-service-0.0.1-SNAPSHOT.jar
[INFO] 
[INFO] --- spring-boot:4.1.2:repackage (repackage) @ decision-service ---
[INFO] Loaded 50 auto-discovered prefixes for remote repository ow2-snapshot (prefixes-ow2-snapshot.txt)
[INFO] Replacing main artifact C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\018-add-the-dashboard-metrics\target\decision-service-0.0.1-SNAPSHOT.jar with repackaged archive, adding nested dependencies in BOOT-INF/.
[INFO] The original artifact has been renamed to C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\018-add-the-dashboard-metrics\target\decision-service-0.0.1-SNAPSHOT.jar.original
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
[INFO] Total time:  08:45 min
[INFO] Finished at: 2026-11-29T21:52:10-05:00
[INFO] ------------------------------------------------------------------------
```
