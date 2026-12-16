# Reservia Booking API

Reservia is a production-oriented multitenant booking API. It runs as a portable non-root Java 21 container, migrates PostgreSQL with Flyway, validates OIDC JWTs, publishes public health probes, and keeps Prometheus metrics behind bearer authentication.

## Local Quick Path

Prerequisites: Java 21 and Docker with Docker Compose.

1. Start PostgreSQL: `docker compose up -d postgres`.
2. Set `OIDC_ISSUER_URI` and `OIDC_AUDIENCE` for your identity provider.
3. Run `./mvnw spring-boot:run -Dspring-boot.run.profiles=local`.
4. Check `http://localhost:8080/actuator/health/readiness`.

PowerShell uses `$env:OIDC_ISSUER_URI="https://idp.example.com"`, `$env:OIDC_AUDIENCE="booking-api"`, and `./mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=local`. The `local` profile is explicit because its database credentials are development-only. Stop PostgreSQL with `docker compose down`; add `--volumes` only when local data should be deleted.

## Runtime Contract

Production has no database or OIDC defaults. Supply every required value externally.

| Variable | Requirement |
|----------|-------------|
| `DB_HOST` | PostgreSQL host; required unless `DB_URL` is set |
| `DB_PORT` | PostgreSQL port; defaults to `5432` |
| `DB_NAME` | PostgreSQL database; required unless `DB_URL` is set |
| `DB_USERNAME` | PostgreSQL user; required |
| `DB_PASSWORD` | PostgreSQL password; required secret |
| `DB_URL` | Optional full JDBC override, such as `jdbc:postgresql://db:5432/reservia` |
| `OIDC_ISSUER_URI` | Required trusted issuer URL |
| `OIDC_AUDIENCE` | Required API audience |
| `OIDC_JWK_SET_URI` | Optional explicit JWK Set URL; skips issuer discovery but not issuer, timestamp, signature, or audience validation |
| `PORT` | HTTP port supplied by platforms such as Render; falls back to `SERVER_PORT`, then `8080` |
| `APP_VERSION` | Optional version emitted in structured logs |

OIDC URLs are deployment-specific configuration even when they are not secrets. Never commit database passwords, bearer tokens, or private signing keys.

## Docker

Build and run the same image on a workstation, Render, or a future VPS:

```bash
docker build --tag reservia:local .
docker run --rm --name reservia --publish 8080:8080 \
  --env DB_HOST=host.docker.internal --env DB_PORT=5432 \
  --env DB_NAME=booking_platform --env DB_USERNAME=booking_local \
  --env DB_PASSWORD=booking_local \
  --env OIDC_ISSUER_URI=https://idp.example.com \
  --env OIDC_AUDIENCE=booking-api reservia:local
```

The image declares UID/GID `10001`, contains only the JRE and application JAR at runtime, and emits ECS JSON to stdout. For a Linux host database, replace `host.docker.internal` with a reachable host or place both containers on one Docker network.

## Render Blueprint

`render.yaml` describes, but does not deploy, a Docker web service and private PostgreSQL database.

1. Review Render plan, region, and cost choices before creating resources.
2. Create a Blueprint from this repository in the Render dashboard.
3. Enter `OIDC_ISSUER_URI` and `OIDC_AUDIENCE` when prompted.
4. Leave `OIDC_JWK_SET_URI` blank for issuer discovery, or set it to the trusted provider's JWK Set URL.
5. Confirm the first deploy reaches `/actuator/health/readiness` before sending traffic.

Database host, port, name, user, and password are wired from the managed database; no credential is hardcoded. `autoDeployTrigger: checksPass` waits for repository checks. No Render deployment or cloud resource creation has been performed by this repository change.

## Operations

| Endpoint | Access | Meaning |
|----------|--------|---------|
| `/actuator/health/liveness` | Public | Application process state only; never depends on PostgreSQL |
| `/actuator/health/readiness` | Public | Application readiness plus PostgreSQL connectivity |
| `/actuator/prometheus` | Valid bearer JWT | Prometheus text metrics; issuer and audience rules match API authentication |

Render uses readiness as `healthCheckPath`, so an instance with an unavailable database does not receive traffic. Liveness remains healthy during a database outage and avoids restart loops caused by an external dependency.

Prometheus clients must send `Authorization: Bearer <token>`. Reservia does not expose an anonymous metrics route. Render private Prometheus discovery is intentionally deferred to a later operational stage.

### Startup And Migration

Flyway validates and applies pending migrations before JPA starts; Hibernate then validates the resulting schema. A migration or database failure prevents readiness and application startup. Do not bypass a failed migration by changing Hibernate to create or update production schemas.

Structured console logs use Spring Boot's built-in ECS JSON format and include stable `service.name` and `service.version` fields. Keep stdout/stderr attached to the platform log collector.

## Verification

Run the repository checks from a clean Docker-capable environment:

```bash
./mvnw -Dtest=OperationalEndpointsIntegrationTests test
./mvnw test
./mvnw package
docker compose config --quiet
docker build --tag reservia:ops-verification .
docker inspect reservia:ops-verification --format '{{.Config.User}}'
git diff --check
```

The focused test uses PostgreSQL Testcontainers and an in-process JWK endpoint. It signs real JWTs and proves probe composition, metrics security, and explicit JWK validation without contacting a real identity provider. CI additionally starts the built image and PostgreSQL on an isolated network, waits for readiness, checks both probes, expects HTTP `401` from anonymous metrics, and always removes its containers and network.

## Rollout And Rollback

Before rollout, verify CI, review pending Flyway migrations, confirm required environment values, and retain the previously known-good image or Render deploy. After rollout, check readiness, inspect structured startup logs, make an authenticated metrics request, and exercise one tenant-scoped API path.

If startup, migration, or probes fail, inspect application and PostgreSQL logs first. Roll back to the previous deploy or immutable image after confirming the database migration is backward-compatible. Never roll back schema state by deleting Flyway history; use a reviewed forward repair migration.

## Troubleshooting

| Symptom | Check |
|---------|-------|
| Startup reports an unresolved placeholder | Provide every required database and OIDC variable, or activate `local` only for development |
| Readiness is `DOWN` while liveness is `UP` | Verify PostgreSQL DNS, port, credentials, capacity, and migration logs |
| JWT startup attempts issuer discovery | Set a valid `OIDC_JWK_SET_URI` when deterministic startup is required |
| Authenticated metrics returns `401` | Verify signature, expiration, issuer, and `OIDC_AUDIENCE` |
| Container cannot reach workstation PostgreSQL | Use a reachable host address or a shared Docker network |

## Future VPS Path

The next infrastructure-learning stage can run this unchanged OCI image behind a TLS reverse proxy on a VPS. Add image registry publishing, host firewalling, secret injection, PostgreSQL backup/restore drills, log and metric collection, process supervision, certificate renewal, and host patching there. Those responsibilities are intentionally not hidden inside the Render-first slice.

## Architecture Boundaries

Reservia remains a modular monolith under `com.portfolio.booking`. Tenant authorization comes from current database memberships, not token role or tenant claims. `ADMIN` manages memberships and configuration; `ADMIN` and `MEMBER` perform operational reads and create bookings. End-customer identity, multiple trusted issuers, identity-provider administration, image publishing, and production deployment remain outside this work unit.
