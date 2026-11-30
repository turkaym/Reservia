# Booking Platform API Foundation

This repository provides the executable foundation for a generic multitenant booking SaaS. It establishes the Java 21 build, PostgreSQL integration, secure HTTP defaults, local infrastructure, and CI boundary on which domain capabilities will be added.

## Quick Start

Prerequisites: Java 21 and Docker with Docker Compose.

```bash
docker compose up -d
./mvnw spring-boot:run
```

On Windows PowerShell, run `./mvnw.cmd spring-boot:run`. The application starts on `http://localhost:8080`, and `GET /actuator/health` is the only anonymously accessible HTTP route.

## Architecture Decisions

| Area | Decision |
|------|----------|
| Structure | Begin as a modular monolith under `com.portfolio.booking`; introduce modules with business capabilities rather than technical layers. |
| Tenancy | Treat tenant isolation as a server-side security boundary in future domain slices. |
| Persistence | Use PostgreSQL with Flyway-owned schema evolution; Hibernate validates rather than creates the schema. |
| Security | Permit health checks and deny every other request until explicit authentication and authorization policies are implemented. |
| Configuration | Read deployable values from environment variables and provide only local-development defaults. |

The OAuth2 resource-server dependency is present for the planned JWT boundary, but no issuer or tenant authorization model is invented in this foundation slice.

## Local Infrastructure

`docker-compose.yml` runs PostgreSQL on port `5432` with intentionally local-only credentials:

| Variable | Default |
|----------|---------|
| `DB_URL` | `jdbc:postgresql://localhost:5432/booking_platform` |
| `DB_USERNAME` | `booking_local` |
| `DB_PASSWORD` | `booking_local` |
| `SERVER_PORT` | `8080` |

Stop the database with `docker compose down`. Add `--volumes` only when local data should be deleted.

## Tests

Run the test suite and produce the executable package through the Maven Wrapper:

```bash
./mvnw test
./mvnw package
```

The baseline context test excludes database auto-configuration so it remains deterministic and does not require Docker. PostgreSQL and JUnit Testcontainers support is included for later persistence integration tests.

## First-Slice Non-Goals

- Business entities, repositories, services, and booking endpoints.
- Tenant resolution, membership, or authorization rules.
- JWT issuer configuration and identity-provider integration.
- Database schema migrations; Flyway is wired but no domain schema exists yet.
- Production deployment and broader observability policy.
