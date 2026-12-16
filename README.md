# Booking Platform API Foundation

This repository provides a generic multitenant booking SaaS backend. It combines Java 21, PostgreSQL, OAuth2/OIDC JWT authentication, and database-authoritative tenant authorization across catalog, availability, and booking capabilities.

## Quick Start

Prerequisites: Java 21 and Docker with Docker Compose.

```bash
docker compose up -d
export OIDC_ISSUER_URI=https://idp.example.com
export OIDC_AUDIENCE=booking-api
./mvnw spring-boot:run
```

On Windows PowerShell, set the variables with `$env:OIDC_ISSUER_URI` and `$env:OIDC_AUDIENCE`, then run `./mvnw.cmd spring-boot:run`. The application starts on `http://localhost:8080`; `GET /actuator/health` is public and every other HTTP route requires a valid bearer JWT.

## Architecture Decisions

| Area | Decision |
|------|----------|
| Structure | Begin as a modular monolith under `com.portfolio.booking`; introduce modules with business capabilities rather than technical layers. |
| Tenancy | Select tenants from operation inputs and authorize them against current database memberships. |
| Persistence | Use PostgreSQL with Flyway-owned schema evolution; Hibernate validates rather than creates the schema. |
| Security | Validate JWT issuer, signature, timestamps, and audience; use validated `sub` as identity and ignore token role or tenant claims for authorization. |
| Configuration | Read deployable values from environment variables and provide only local-development defaults. |

HTTP sessions are disabled. Service methods enforce the same tenant policies as HTTP adapters: `ADMIN` manages memberships and configuration, while `ADMIN` and `MEMBER` may perform operational reads and create bookings. A tenant creator becomes its first `ADMIN` in the tenant creation transaction.

## Local Infrastructure

`docker-compose.yml` runs PostgreSQL on port `5432` with intentionally local-only credentials:

| Variable | Default |
|----------|---------|
| `DB_URL` | `jdbc:postgresql://localhost:5432/booking_platform` |
| `DB_USERNAME` | `booking_local` |
| `DB_PASSWORD` | `booking_local` |
| `SERVER_PORT` | `8080` |
| `OIDC_ISSUER_URI` | Required; trusted OIDC issuer URL |
| `OIDC_AUDIENCE` | Required; accepted resource-server audience |

Stop the database with `docker compose down`. Add `--volumes` only when local data should be deleted.

## Tests

Run the test suite and produce the executable package through the Maven Wrapper:

```bash
./mvnw test
./mvnw package
```

The baseline context test excludes database auto-configuration so it remains deterministic and does not require Docker. Persistence and security integration tests use PostgreSQL Testcontainers, mocked test decoders, and Spring Security test JWTs; they never contact an external identity provider.

## Current Non-Goals

- End-customer identity and per-customer booking ownership.
- Token tenant or role claims as authorization inputs.
- Multiple trusted issuers in one deployment.
- Identity-provider provisioning or administration.
- Production deployment and broader observability policy.
