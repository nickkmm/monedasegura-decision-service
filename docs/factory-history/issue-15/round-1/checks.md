GATE: PASS
COMMIT: 0bab768bbe78fa38421375d2e73da7e89956d80d

## Summary
- checks.sh passed in 170s
- Protected paths: none changed
- Commit 0bab768

## Protected paths
None changed.

## checks.sh
Exit 0 in 170s. Last 80 lines of checks.log:

```
2026-11-29T01:12:41.332-05:00  WARN 26124 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction a43a0177-10b9-46a8-baef-1ec8fb81aa12 (NO_MODEL): org.springframework.web.client.HttpServerErrorException$ServiceUnavailable
2026-11-29T01:12:41.337-05:00  WARN 26124 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction fa0557e4-dac4-46df-862e-011f6ec2a82e (NO_MODEL): org.springframework.web.client.HttpServerErrorException$ServiceUnavailable
2026-11-29T01:12:41.341-05:00  WARN 26124 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 80beabca-7fe8-4ac9-9caf-ccfffef334b6 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:12:41.345-05:00  WARN 26124 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction f2a286a9-9654-4d99-a9fc-e97a37fac4ab (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:12:41.350-05:00  WARN 26124 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 254b621d-41e8-4c1a-b700-81e632b4d131 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:12:41.358-05:00  WARN 26124 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction c0bea161-5ec7-4ebb-b385-0efebbf76d3d (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:12:41.367-05:00  WARN 26124 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 5a312e5e-05b8-4caa-a4cc-9d71690573ad (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:12:41.382-05:00  WARN 26124 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction a59715f2-eec6-47a6-a948-25a1e32c4c7e (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:12:41.554-05:00  WARN 26124 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction fbc0b894-536b-4104-bb3a-ab452b54092b (TIMEOUT): org.springframework.web.client.ResourceAccessException
2026-11-29T01:12:41.570-05:00  WARN 26124 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 8dc276cf-08c6-4565-b125-ea49d58e2367 (ERROR): org.springframework.web.client.RestClientException
2026-11-29T01:12:41.573-05:00  WARN 26124 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 8eeb4fc1-c2eb-468a-ab35-f09664dce7ba (ERROR): org.springframework.web.client.RestClientException
2026-11-29T01:12:41.577-05:00  WARN 26124 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 6af1f4cd-d7c6-46d7-82e6-5f97b88ddf00 (ERROR): org.springframework.web.client.RestClientException
2026-11-29T01:12:41.579-05:00  WARN 26124 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 1a3a6adb-1e92-4974-9f29-b27d20f908bb (ERROR): org.springframework.web.client.RestClientException
2026-11-29T01:12:41.582-05:00  WARN 26124 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 90c1553a-ba32-4389-82ad-baf3de1b5530 (ERROR): org.springframework.web.client.RestClientException
2026-11-29T01:12:41.585-05:00  WARN 26124 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 5edcc906-76f9-4f88-97b0-2b58c042bde6 (ERROR): org.springframework.web.client.RestClientException
2026-11-29T01:12:41.587-05:00  WARN 26124 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 5947cd9e-5d0c-455b-ba7a-c784bb1046b6 (ERROR): org.springframework.web.client.RestClientException
2026-11-29T01:12:41.589-05:00  WARN 26124 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 650d1351-2cfc-495d-8877-985172cc80e9 (ERROR): org.springframework.web.client.RestClientException
2026-11-29T01:12:41.592-05:00  WARN 26124 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction e2fc0773-001b-43a1-a0a8-7ab4103a7399 (ERROR): org.springframework.web.client.RestClientException
2026-11-29T01:12:41.595-05:00  WARN 26124 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction ce1b35d3-e6b2-401e-83ef-82d58f2e7904 (ERROR): org.springframework.web.client.RestClientException
2026-11-29T01:12:41.623-05:00  WARN 26124 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction b84e81ef-3d89-427e-b75a-aa0ce0d4c71a (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:12:41.626-05:00  WARN 26124 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction fd06a959-fd2b-4c8e-858c-d2418c4fb489 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:12:41.629-05:00  WARN 26124 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction cc169ab0-28bf-44d4-9e77-9834d4580d3b (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:12:41.633-05:00  WARN 26124 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 6914a1fe-cdee-473c-83df-bb5911604ac9 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:12:41.636-05:00  WARN 26124 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 32447bb9-d3ce-40cc-a733-49190a293c5a (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:12:41.639-05:00  WARN 26124 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction eeb59d61-8c7f-42b1-adfa-774347d4c3c9 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:12:41.642-05:00  WARN 26124 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 24394d5e-70ba-4818-9259-5ad6931f9b07 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:12:41.647-05:00  WARN 26124 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 689f9b87-206e-48e1-ae97-fa592502ba9c (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:12:41.649-05:00  WARN 26124 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 8e4d3217-20cf-448a-8bf7-427124bc2375 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:12:41.652-05:00  WARN 26124 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 621579fa-c4dc-48b6-a9c3-3b534d330bb0 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:12:42.079-05:00 ERROR 26124 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction d363ef64-0dfa-4323-964f-6cf6044ee916 with status 400
2026-11-29T01:12:42.082-05:00 ERROR 26124 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction af145811-2a1f-4f85-afc3-996744b1cf3b with status 400
2026-11-29T01:12:42.085-05:00 ERROR 26124 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction 3c9f1965-ef09-4e6c-8227-a8a4e357f5b0 with status 400
2026-11-29T01:12:42.087-05:00 ERROR 26124 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction 5c5160e5-5c09-4e41-95e5-5ef5f42d8504 with status 400
2026-11-29T01:12:42.089-05:00 ERROR 26124 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction 2c03a3d3-001f-4147-b5b2-a9949bcc585e with status 400
2026-11-29T01:12:42.091-05:00 ERROR 26124 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction 5d5010a4-c5e8-433d-ae42-ba1e0d6de12c with status 400
2026-11-29T01:12:42.093-05:00 ERROR 26124 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction 2b1c545d-8c49-4660-94a2-030e90e8bf56 with status 400
2026-11-29T01:12:42.095-05:00 ERROR 26124 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction 4443b5e7-a9e6-41bd-8bca-25d99ac60d08 with status 400
2026-11-29T01:12:42.097-05:00 ERROR 26124 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction b547ae28-b28b-49c4-8d49-82ad57fae168 with status 400
2026-11-29T01:12:42.102-05:00 ERROR 26124 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction 4c64d73f-925a-4a0c-8425-9c557490359b with status 400
2026-11-29T01:12:42.114-05:00  WARN 26124 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 9c904f37-799a-4705-b992-05877c181075 (NO_MODEL): org.springframework.web.client.HttpServerErrorException$ServiceUnavailable
2026-11-29T01:12:42.274-05:00  WARN 26124 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction e37680e2-ddbc-42e5-9d4f-4dc86e00a109 (TIMEOUT): org.springframework.web.client.ResourceAccessException
2026-11-29T01:12:42.291-05:00  WARN 26124 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 882f816c-6dd2-42d7-bab1-e88bbc805e23 (ERROR): org.springframework.web.client.ResourceAccessException
[INFO] Tests run: 11, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1.110 s -- in com.monedasegura.decision.scoring.ScoringClientTests
[INFO] Running com.monedasegura.decision.scoring.ScoringModelClientTests
[INFO] Tests run: 7, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 2.230 s -- in com.monedasegura.decision.scoring.ScoringModelClientTests
[INFO] Running com.monedasegura.decision.security.JwtSecretValidationTests
2026-11-29T01:12:44.550-05:00  WARN 26124 --- [decision-service] [           main] s.c.a.AnnotationConfigApplicationContext : Exception encountered during context initialization - cancelling refresh attempt: org.springframework.beans.factory.UnsatisfiedDependencyException: Error creating bean with name 'jwtEncoder' defined in com.monedasegura.decision.security.JwtConfiguration: Unsatisfied dependency expressed through method 'jwtEncoder' parameter 0: Error creating bean with name 'security.jwt-com.monedasegura.decision.security.JwtProperties': Could not bind properties to 'JwtProperties' : prefix=security.jwt, ignoreInvalidFields=false, ignoreUnknownFields=true
2026-11-29T01:12:44.557-05:00  WARN 26124 --- [decision-service] [           main] s.c.a.AnnotationConfigApplicationContext : Exception encountered during context initialization - cancelling refresh attempt: org.springframework.beans.factory.UnsatisfiedDependencyException: Error creating bean with name 'jwtEncoder' defined in com.monedasegura.decision.security.JwtConfiguration: Unsatisfied dependency expressed through method 'jwtEncoder' parameter 0: Error creating bean with name 'security.jwt-com.monedasegura.decision.security.JwtProperties': Could not bind properties to 'JwtProperties' : prefix=security.jwt, ignoreInvalidFields=false, ignoreUnknownFields=true
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.032 s -- in com.monedasegura.decision.security.JwtSecretValidationTests
[INFO] Running com.monedasegura.decision.web.ErrorHandlingTests
2026-11-29T01:12:44.560-05:00  INFO 26124 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.ErrorHandlingTests]: ErrorHandlingTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T01:12:44.591-05:00  INFO 26124 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.ErrorHandlingTests
2026-11-29T01:12:44.592-05:00  INFO 26124 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.ErrorHandlingTests]: ErrorHandlingTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T01:12:44.599-05:00  INFO 26124 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.ErrorHandlingTests
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.776 s -- in com.monedasegura.decision.web.ErrorHandlingTests
[INFO] Running com.monedasegura.decision.web.SecurityErrorTests
2026-11-29T01:12:45.337-05:00  INFO 26124 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.SecurityErrorTests]: SecurityErrorTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T01:12:45.344-05:00  INFO 26124 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.SecurityErrorTests
2026-11-29T01:12:45.345-05:00  INFO 26124 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.SecurityErrorTests]: SecurityErrorTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T01:12:45.351-05:00  INFO 26124 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.SecurityErrorTests
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.174 s -- in com.monedasegura.decision.web.SecurityErrorTests
[INFO] 
[INFO] Results:
[INFO] 
[INFO] Tests run: 150, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] 
[INFO] --- jar:3.5.1:jar (default-jar) @ decision-service ---
[INFO] Building jar: C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\009-add-the-model-registry\target\decision-service-0.0.1-SNAPSHOT.jar
[INFO] 
[INFO] --- spring-boot:4.1.2:repackage (repackage) @ decision-service ---
[INFO] Loaded 50 auto-discovered prefixes for remote repository ow2-snapshot (prefixes-ow2-snapshot.txt)
[INFO] Replacing main artifact C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\009-add-the-model-registry\target\decision-service-0.0.1-SNAPSHOT.jar with repackaged archive, adding nested dependencies in BOOT-INF/.
[INFO] The original artifact has been renamed to C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\009-add-the-model-registry\target\decision-service-0.0.1-SNAPSHOT.jar.original
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
[INFO] Total time:  02:45 min
[INFO] Finished at: 2026-11-29T01:13:13-05:00
[INFO] ------------------------------------------------------------------------
```
