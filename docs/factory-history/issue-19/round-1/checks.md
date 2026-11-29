GATE: PASS
COMMIT: 9e96bafa934cdf22feae19c46f07a7d497951f71

## Summary
- checks.sh passed in 338s
- Protected paths: none changed
- Commit 9e96baf

## Protected paths
None changed.

## checks.sh
Exit 0 in 338s. Last 80 lines of checks.log:

```
	sasl.oauthbearer.jwt.validator.class = class org.apache.kafka.common.security.oauthbearer.DefaultJwtValidator
	sasl.oauthbearer.scope = null
	sasl.oauthbearer.scope.claim.name = scope
	sasl.oauthbearer.sub.claim.name = sub
	sasl.oauthbearer.token.endpoint.url = null
	security.protocol = PLAINTEXT
	security.providers = null
	send.buffer.bytes = 131072
	socket.connection.setup.timeout.max.ms = 30000
	socket.connection.setup.timeout.ms = 10000
	ssl.cipher.suites = []
	ssl.enabled.protocols = [TLSv1.2, TLSv1.3]
	ssl.endpoint.identification.algorithm = https
	ssl.engine.factory.class = null
	ssl.key.password = null
	ssl.keymanager.algorithm = SunX509
	ssl.keystore.certificate.chain = null
	ssl.keystore.key = null
	ssl.keystore.location = null
	ssl.keystore.password = null
	ssl.keystore.type = JKS
	ssl.protocol = TLSv1.3
	ssl.provider = null
	ssl.secure.random.implementation = null
	ssl.trustmanager.algorithm = PKIX
	ssl.truststore.certificates = null
	ssl.truststore.location = null
	ssl.truststore.password = null
	ssl.truststore.type = JKS
	transaction.timeout.ms = 60000
	transaction.two.phase.commit.enable = false
	transactional.id = null
	value.serializer = class org.springframework.kafka.support.serializer.JacksonJsonSerializer

2026-11-29T16:15:49.009-05:00  INFO 9288 --- [decision-service] [         task-1] o.a.k.c.t.i.KafkaMetricsCollector        : initializing Kafka metrics collector
2026-11-29T16:15:49.011-05:00  INFO 9288 --- [decision-service] [         task-1] o.a.k.clients.producer.KafkaProducer     : [Producer clientId=decision-service-producer-1] Instantiated an idempotent producer.
2026-11-29T16:15:49.024-05:00  INFO 9288 --- [decision-service] [         task-1] o.a.kafka.common.utils.AppInfoParser     : Kafka version: 4.2.2
2026-11-29T16:15:49.024-05:00  INFO 9288 --- [decision-service] [         task-1] o.a.kafka.common.utils.AppInfoParser     : Kafka commitId: c5e942859576203e
2026-11-29T16:15:49.024-05:00  INFO 9288 --- [decision-service] [         task-1] o.a.kafka.common.utils.AppInfoParser     : Kafka startTimeMs: 1795986949024
2026-11-29T16:15:49.057-05:00  INFO 9288 --- [decision-service] [vice-producer-1] org.apache.kafka.clients.Metadata        : [Producer clientId=decision-service-producer-1] Cluster ID: 4L6g3nShT-eMCtK--X86sw
2026-11-29T16:15:49.058-05:00  INFO 9288 --- [decision-service] [vice-producer-1] o.a.k.c.p.internals.TransactionManager   : [Producer clientId=decision-service-producer-1] ProducerId set to 4 with epoch 0
2026-11-29T16:15:49.973-05:00  WARN 9288 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 04f62e63-e234-41d6-b02f-9fa1c8f9fbee (NO_MODEL): org.springframework.web.client.HttpServerErrorException$ServiceUnavailable
[INFO] Tests run: 13, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 62.21 s -- in com.monedasegura.decision.transaction.TransactionIngestionTests
[INFO] Running com.monedasegura.decision.web.ErrorHandlingTests
2026-11-29T16:15:50.630-05:00  INFO 9288 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.ErrorHandlingTests]: ErrorHandlingTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T16:15:50.649-05:00  INFO 9288 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.ErrorHandlingTests
2026-11-29T16:15:50.650-05:00  INFO 9288 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.ErrorHandlingTests]: ErrorHandlingTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T16:15:50.656-05:00  INFO 9288 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.ErrorHandlingTests
2026-11-29T16:15:50.658-05:00  INFO 9288 --- [decision-service] [           main] o.a.k.clients.producer.KafkaProducer     : [Producer clientId=decision-service-producer-1] Closing the Kafka producer with timeoutMillis = 30000 ms.
2026-11-29T16:15:50.665-05:00  INFO 9288 --- [decision-service] [           main] o.apache.kafka.common.metrics.Metrics    : Metrics scheduler closed
2026-11-29T16:15:50.665-05:00  INFO 9288 --- [decision-service] [           main] o.apache.kafka.common.metrics.Metrics    : Closing reporter org.apache.kafka.common.metrics.JmxReporter
2026-11-29T16:15:50.665-05:00  INFO 9288 --- [decision-service] [           main] o.apache.kafka.common.metrics.Metrics    : Closing reporter org.apache.kafka.common.telemetry.internals.ClientTelemetryReporter
2026-11-29T16:15:50.665-05:00  INFO 9288 --- [decision-service] [           main] o.apache.kafka.common.metrics.Metrics    : Metrics reporters closed
2026-11-29T16:15:50.665-05:00  INFO 9288 --- [decision-service] [           main] o.a.kafka.common.utils.AppInfoParser     : App info kafka.producer for decision-service-producer-1 unregistered
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.702 s -- in com.monedasegura.decision.web.ErrorHandlingTests
[INFO] Running com.monedasegura.decision.web.SecurityErrorTests
2026-11-29T16:15:51.332-05:00  INFO 9288 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.SecurityErrorTests]: SecurityErrorTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T16:15:51.338-05:00  INFO 9288 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.SecurityErrorTests
2026-11-29T16:15:51.338-05:00  INFO 9288 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.SecurityErrorTests]: SecurityErrorTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T16:15:51.343-05:00  INFO 9288 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.SecurityErrorTests
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.158 s -- in com.monedasegura.decision.web.SecurityErrorTests
[INFO] 
[INFO] Results:
[INFO] 
[INFO] Tests run: 225, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] 
[INFO] --- jar:3.5.1:jar (default-jar) @ decision-service ---
[INFO] Building jar: C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\014-add-rule-version-backtests\target\decision-service-0.0.1-SNAPSHOT.jar
[INFO] 
[INFO] --- spring-boot:4.1.2:repackage (repackage) @ decision-service ---
[INFO] Loaded 50 auto-discovered prefixes for remote repository ow2-snapshot (prefixes-ow2-snapshot.txt)
[INFO] Replacing main artifact C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\014-add-rule-version-backtests\target\decision-service-0.0.1-SNAPSHOT.jar with repackaged archive, adding nested dependencies in BOOT-INF/.
[INFO] The original artifact has been renamed to C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\014-add-rule-version-backtests\target\decision-service-0.0.1-SNAPSHOT.jar.original
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
[INFO] Total time:  05:35 min
[INFO] Finished at: 2026-11-29T16:16:02-05:00
[INFO] ------------------------------------------------------------------------
```
