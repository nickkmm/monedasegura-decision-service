GATE: PASS
COMMIT: ae2194464582a409ccfe6e328fd02f446b3a40ce

## Summary
- checks.sh passed in 189s
- Protected paths: none changed
- Commit ae21944

## Protected paths
None changed.

## checks.sh
Exit 0 in 189s. Last 80 lines of checks.log:

```
2026-11-29T01:09:22.420-05:00  WARN 26464 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction e98e6432-9da7-4ede-b8c3-a52442b4cb82 (NO_MODEL): org.springframework.web.client.HttpServerErrorException$ServiceUnavailable
2026-11-29T01:09:22.426-05:00  WARN 26464 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 33c0b0dd-e8d9-4e7f-b4d5-a944de1fa0ba (NO_MODEL): org.springframework.web.client.HttpServerErrorException$ServiceUnavailable
2026-11-29T01:09:22.429-05:00  WARN 26464 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction c780c242-21b8-4c10-b700-d3332846638a (NO_MODEL): org.springframework.web.client.HttpServerErrorException$ServiceUnavailable
2026-11-29T01:09:22.433-05:00  WARN 26464 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction db23aa97-62e8-4501-93d7-96d0d6b2ffbd (NO_MODEL): org.springframework.web.client.HttpServerErrorException$ServiceUnavailable
2026-11-29T01:09:22.436-05:00  WARN 26464 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 4dcf7edb-c9ff-49a6-a050-dd91ed161a14 (NO_MODEL): org.springframework.web.client.HttpServerErrorException$ServiceUnavailable
2026-11-29T01:09:22.439-05:00  WARN 26464 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 99fba241-ddb8-465c-a053-3344c64fc886 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:09:22.442-05:00  WARN 26464 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 463453ea-19c3-46e7-b2b0-b7d2e3a6a202 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:09:22.445-05:00  WARN 26464 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 32b9b4f7-fb87-4e24-93b3-8ba8fbe45b5c (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:09:22.448-05:00  WARN 26464 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 4ca46a73-2cc7-4d3a-baf2-ccf25c982074 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:09:22.453-05:00  WARN 26464 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 546f0dd2-dd2e-484e-8fa0-449d53906f0a (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:09:22.464-05:00  WARN 26464 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction dba6b16e-c810-4af0-ac2a-b173f358b387 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:09:22.632-05:00  WARN 26464 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction ab38547a-e029-4039-a32b-e31c76e89b6e (TIMEOUT): org.springframework.web.client.ResourceAccessException
2026-11-29T01:09:22.658-05:00  WARN 26464 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction f6bbd534-e06a-4c29-b8ff-6b7f2cb798b1 (ERROR): org.springframework.web.client.RestClientException
2026-11-29T01:09:22.662-05:00  WARN 26464 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 534ecd5c-8017-4fcb-a364-37160d23fa2b (ERROR): org.springframework.web.client.RestClientException
2026-11-29T01:09:22.666-05:00  WARN 26464 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction ddd4061f-df62-4135-9ef8-45778039bd1d (ERROR): org.springframework.web.client.RestClientException
2026-11-29T01:09:22.669-05:00  WARN 26464 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction f63515b6-2728-48ab-8e7d-93416a3248c9 (ERROR): org.springframework.web.client.RestClientException
2026-11-29T01:09:22.673-05:00  WARN 26464 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 4d58b600-2cfe-4925-8289-3fc6efff6bd1 (ERROR): org.springframework.web.client.RestClientException
2026-11-29T01:09:22.678-05:00  WARN 26464 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 9fd797bb-1b30-4cde-a692-a669ce3f5414 (ERROR): org.springframework.web.client.RestClientException
2026-11-29T01:09:22.683-05:00  WARN 26464 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 241749c0-5365-4a35-972d-ce0657ef2f78 (ERROR): org.springframework.web.client.RestClientException
2026-11-29T01:09:22.687-05:00  WARN 26464 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction c1403f72-60ff-46a7-bd17-5b09af0666be (ERROR): org.springframework.web.client.RestClientException
2026-11-29T01:09:22.691-05:00  WARN 26464 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction bfc1c3e2-dff4-472f-b9fa-d9f614aca3d7 (ERROR): org.springframework.web.client.RestClientException
2026-11-29T01:09:22.694-05:00  WARN 26464 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 6d8a110c-638b-459a-92f1-4a35cfe0c654 (ERROR): org.springframework.web.client.RestClientException
2026-11-29T01:09:22.708-05:00  WARN 26464 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 58c2c5ab-db38-47e4-b818-346639060b18 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:09:22.713-05:00  WARN 26464 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 3a081257-37fb-4ee1-ad31-0c4f3e6c32a1 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:09:22.716-05:00  WARN 26464 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 43279f25-36a9-4a05-8f56-c58db35cf348 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:09:22.720-05:00  WARN 26464 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 733c227b-0748-4ac5-8495-d20e19971ce5 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:09:22.724-05:00  WARN 26464 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction f903ea93-8e63-46be-9496-302ccb94eed0 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:09:22.727-05:00  WARN 26464 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction f3e2d275-d790-4d11-8eae-3077d4f669e8 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:09:22.732-05:00  WARN 26464 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction f442fb9f-9537-4655-94b0-6ad2024b0bbe (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:09:22.736-05:00  WARN 26464 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 5c5236dd-8b4c-4ef0-a2c2-1234dd49dba2 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:09:22.742-05:00  WARN 26464 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 01f182c3-aa6c-4abb-b9d9-22e9d3ab86db (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:09:22.746-05:00  WARN 26464 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction ba768c8b-58e3-4acc-af23-e55d9af631c4 (ERROR): org.springframework.web.client.HttpServerErrorException$InternalServerError
2026-11-29T01:09:23.167-05:00 ERROR 26464 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction 490d8279-f747-403e-b2b0-81f5712277f6 with status 400
2026-11-29T01:09:23.170-05:00 ERROR 26464 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction e9d3b0ec-f144-4512-bd0a-f327b8fdf37b with status 400
2026-11-29T01:09:23.173-05:00 ERROR 26464 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction 43bd174c-036b-4a29-8a6f-9838a5492b2c with status 400
2026-11-29T01:09:23.176-05:00 ERROR 26464 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction ef54c9a1-c0e6-4fb6-a8c7-8945c6d5605a with status 400
2026-11-29T01:09:23.179-05:00 ERROR 26464 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction b6ab02df-420a-4156-8297-dc5965d4e51a with status 400
2026-11-29T01:09:23.182-05:00 ERROR 26464 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction c5062d96-f3e7-46e7-9334-4ecdcca109f1 with status 400
2026-11-29T01:09:23.185-05:00 ERROR 26464 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction 397d3e16-5c53-483b-8ced-f845fb6c2edb with status 400
2026-11-29T01:09:23.187-05:00 ERROR 26464 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction 1af1adf1-5260-47cf-b929-45b1157c6f7e with status 400
2026-11-29T01:09:23.188-05:00 ERROR 26464 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction fac10478-680e-4d6b-85a5-3ec881565b1c with status 400
2026-11-29T01:09:23.190-05:00 ERROR 26464 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : The scoring-service rejected the score request for transaction 45784002-6e9e-4129-9ec8-cbb6038a695c with status 400
2026-11-29T01:09:23.201-05:00  WARN 26464 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction 7be09c1a-0993-40ff-b281-5a58358767a4 (NO_MODEL): org.springframework.web.client.HttpServerErrorException$ServiceUnavailable
2026-11-29T01:09:23.363-05:00  WARN 26464 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction bbfdef9f-80d9-46c8-b9ab-5e0a9b8f8b0b (TIMEOUT): org.springframework.web.client.ResourceAccessException
2026-11-29T01:09:23.381-05:00  WARN 26464 --- [decision-service] [           main] c.m.decision.scoring.ScoringClient       : Scoring unavailable for transaction dcead643-cf3d-4014-8fe7-cff47bd154b7 (ERROR): org.springframework.web.client.ResourceAccessException
[INFO] Tests run: 11, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1.080 s -- in com.monedasegura.decision.scoring.ScoringClientTests
[INFO] Running com.monedasegura.decision.security.JwtSecretValidationTests
2026-11-29T01:09:23.420-05:00  WARN 26464 --- [decision-service] [           main] s.c.a.AnnotationConfigApplicationContext : Exception encountered during context initialization - cancelling refresh attempt: org.springframework.beans.factory.UnsatisfiedDependencyException: Error creating bean with name 'jwtEncoder' defined in com.monedasegura.decision.security.JwtConfiguration: Unsatisfied dependency expressed through method 'jwtEncoder' parameter 0: Error creating bean with name 'security.jwt-com.monedasegura.decision.security.JwtProperties': Could not bind properties to 'JwtProperties' : prefix=security.jwt, ignoreInvalidFields=false, ignoreUnknownFields=true
2026-11-29T01:09:23.428-05:00  WARN 26464 --- [decision-service] [           main] s.c.a.AnnotationConfigApplicationContext : Exception encountered during context initialization - cancelling refresh attempt: org.springframework.beans.factory.UnsatisfiedDependencyException: Error creating bean with name 'jwtEncoder' defined in com.monedasegura.decision.security.JwtConfiguration: Unsatisfied dependency expressed through method 'jwtEncoder' parameter 0: Error creating bean with name 'security.jwt-com.monedasegura.decision.security.JwtProperties': Could not bind properties to 'JwtProperties' : prefix=security.jwt, ignoreInvalidFields=false, ignoreUnknownFields=true
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.044 s -- in com.monedasegura.decision.security.JwtSecretValidationTests
[INFO] Running com.monedasegura.decision.web.ErrorHandlingTests
2026-11-29T01:09:23.432-05:00  INFO 26464 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.ErrorHandlingTests]: ErrorHandlingTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T01:09:23.456-05:00  INFO 26464 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.ErrorHandlingTests
2026-11-29T01:09:23.457-05:00  INFO 26464 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.ErrorHandlingTests]: ErrorHandlingTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T01:09:23.463-05:00  INFO 26464 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.ErrorHandlingTests
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1.010 s -- in com.monedasegura.decision.web.ErrorHandlingTests
[INFO] Running com.monedasegura.decision.web.SecurityErrorTests
2026-11-29T01:09:24.441-05:00  INFO 26464 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.SecurityErrorTests]: SecurityErrorTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T01:09:24.451-05:00  INFO 26464 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.SecurityErrorTests
2026-11-29T01:09:24.452-05:00  INFO 26464 --- [decision-service] [           main] t.c.s.AnnotationConfigContextLoaderUtils : Could not detect default configuration classes for test class [com.monedasegura.decision.web.SecurityErrorTests]: SecurityErrorTests does not declare any static, non-private, non-final, nested classes annotated with @Configuration.
2026-11-29T01:09:24.458-05:00  INFO 26464 --- [decision-service] [           main] .b.t.c.SpringBootTestContextBootstrapper : Found @SpringBootConfiguration com.monedasegura.decision.DecisionServiceApplication for test class com.monedasegura.decision.web.SecurityErrorTests
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.255 s -- in com.monedasegura.decision.web.SecurityErrorTests
[INFO] 
[INFO] Results:
[INFO] 
[INFO] Tests run: 134, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] 
[INFO] --- jar:3.5.1:jar (default-jar) @ decision-service ---
[INFO] 
[INFO] --- spring-boot:4.1.2:repackage (repackage) @ decision-service ---
[INFO] Loaded 50 auto-discovered prefixes for remote repository ow2-snapshot (prefixes-ow2-snapshot.txt)
[INFO] Replacing main artifact C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\008-add-the-rules-api\target\decision-service-0.0.1-SNAPSHOT.jar with repackaged archive, adding nested dependencies in BOOT-INF/.
[INFO] The original artifact has been renamed to C:\Users\nicol\OneDrive\Documentos\icesi\securemoney\monedasegura-decision-service\.worktrees\008-add-the-rules-api\target\decision-service-0.0.1-SNAPSHOT.jar.original
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
[INFO] Total time:  03:06 min
[INFO] Finished at: 2026-11-29T01:09:30-05:00
[INFO] ------------------------------------------------------------------------
```
