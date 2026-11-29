# monedasegura-decision-service

Core of MonedaSegura: transactions, features, rules, decisions, cases, RBAC, Kafka re-evaluation and daily retraining.

**Stack:** Spring Boot 4.1 · Java 21 · **Owners:** Nicolás · **Status:** skeleton

Part of MonedaSegura (Universidad Icesi + Lovelytics). The shared specification — context, MVP plan, data model, architecture and API contracts — lives in [`monedasegura-infra`](https://github.com/nickkmm/monedasegura-infra), cloned next to this repo inside a `SecureMoney/` workspace folder. Contract: `../monedasegura-infra/docs/api/decision-api.yaml` (implements) and `scoring-api.yaml` (calls).

## Run

```bash
./mvnw verify
./mvnw spring-boot:run          # http://localhost:8080/api/v1/actuator/health
docker build -t monedasegura/decision-service:dev .
```

The tests start Postgres with Testcontainers, so `./mvnw verify` needs a running Docker. `spring-boot:run` needs a database: set `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME` and `SPRING_DATASOURCE_PASSWORD`, or start the infra compose stack below.

`JWT_SECRET` is required: the app does not start unless it is set to a secret of at least 32 bytes. `DEMO_USERS_PASSWORD` is optional: when set, the app creates the six demo users (one per role, `@monedasegura.co` emails) with that password on startup. The tests use the test-only secret in `src/test/resources/config/application.yml`.

The scoring-service is called at `SCORING_SERVICE_URL` (default `http://localhost:8000`) with the shared secret `SCORING_SERVICE_TOKEN`, sent as the `X-Service-Token` header. The token has an empty default and comes only from the environment; the app starts without it, and every score call then fails and the decision uses rules only.

Sign in and call the API with the token:

```bash
curl -s -X POST http://localhost:8080/api/v1/auth/login   -H 'Content-Type: application/json'   -d '{"email":"camilo.torres@monedasegura.co","password":"<DEMO_USERS_PASSWORD>"}'
curl -s http://localhost:8080/api/v1/me -H 'Authorization: Bearer <accessToken>'
```

The whole stack (Postgres, Redis, Kafka and the three services) runs from `../monedasegura-infra` with `docker compose --profile apps up -d --build`.

## Contributing

Branch from `develop` (`feature/…`, `fix/…`, `docs/…`) and open a PR against `develop`; `main` only receives `develop → main` from Nicolás. CI must pass. Everything is in English; only user-facing app text is in Spanish. Agent instructions: [`AGENTS.md`](AGENTS.md).
