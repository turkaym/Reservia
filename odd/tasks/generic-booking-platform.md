# Generic Multitenant Booking Platform

## Objective

Build a production-minded booking API that lets independent businesses configure services, resources, availability, and reservations without exposing data across tenants.

## Problem

Different businesses need the same core booking capabilities, but vertical-specific models make reuse difficult. The platform needs neutral domain concepts and server-side tenant isolation while remaining understandable, testable, and deployable as a portfolio project.

## Why

The project demonstrates Java, Spring Boot, Spring Security, persistence, concurrency control, automated testing, Git/GitHub practices, CI, observability, containers, and deployment through coherent business increments.

## Authorized Scope

- A REST API for multiple independent businesses.
- Tenant-scoped users, services, resources, availability, and bookings.
- Authentication and authorization enforced by the backend.
- PostgreSQL persistence with versioned migrations.
- Deterministic unit and integration tests, including tenant-isolation and concurrency scenarios.
- Containerized local development, CI, operational health checks, and deployment documentation.

## First Release Non-goals

- Payments and invoicing.
- A customer-facing frontend.
- Marketplace discovery across businesses.
- Cross-region scaling.
- Business-specific workflows such as medical records or sports tournaments.

## Constraints and Decisions

- Use neutral domain language rather than vertical-specific entities.
- Treat tenant isolation as a security boundary, not a UI filter.
- Start as a modular monolith; extract services only when evidence justifies it.
- Keep tests and documentation in the same work unit as the behavior they prove.
- Delivery strategy: `ask-on-risk`, resolved to chained delivery.
- Chain strategy: `stacked-to-main`.
- Technical artifacts are written in English.

## Acceptance Criteria

- A business administrator can configure bookable services and resources.
- Availability can be defined without coupling the model to one industry.
- A customer can create a booking only for an available tenant-owned resource.
- Concurrent requests cannot successfully reserve the same capacity.
- A user from one tenant cannot read or mutate another tenant's data.
- Security, validation, persistence, and concurrency contracts are covered by automated tests.
- CI builds and tests the project from a clean checkout.
- The application can be run locally with containers and exposes operational health information.

## Review Workload Forecast

- Estimated authored change: 1,500-2,500 lines across the complete project.
- Chained PRs recommended: Yes.
- Strategy: stacked PRs targeting `main` in dependency order.
- Planning heuristic: keep each coherent work unit near 400 authored changed lines when practical; never omit tests or documentation to meet the heuristic.

## Task Checklist

- [ ] **FND-001 — Bootstrap the executable foundation**
  - Initialize Git with `main` and create a feature branch.
  - Create a Java/Spring Boot Maven application with PostgreSQL, Flyway, validation, security, Actuator, and test dependencies.
  - Add containerized local PostgreSQL configuration, CI, baseline configuration, and architecture-focused README.
  - Prove the application context starts through an automated test.
  - Route: delegated direct.
  - Trigger evidence: the work creates multiple non-trivial build, runtime, CI, documentation, and test files.
  - Checks: Maven test suite; Maven package; Docker Compose configuration validation when Docker is available.
  - Rollback boundary: remove the bootstrap files and initial Git work-unit commit without affecting domain behavior.
  - Evidence: implementation complete; work-unit commit pending. RED: `mvn test` failed because `BookingPlatformApplication` did not exist. GREEN: `mvnw.cmd test` passed with 1 test. Package build passed. Docker Compose configuration validation passed.

- [ ] **TEN-001 — Establish tenant ownership and isolation primitives**
  - Model tenants and memberships with explicit tenant-scoped repository contracts.
  - Add migrations and integration tests proving cross-tenant access is rejected.
  - Route: delegated direct.
  - Trigger evidence: coordinated domain, persistence, security, migration, and test changes.
  - Evidence: pending.

- [ ] **CAT-001 — Configure services and bookable resources**
  - Add tenant-scoped service and resource management with validation and authorization.
  - Cover externally visible API behavior with integration tests.
  - Route: delegated direct.
  - Trigger evidence: coordinated API, application, domain, persistence, and test changes.
  - Evidence: pending.

- [ ] **AVL-001 — Define reusable availability rules**
  - Represent recurring availability and exceptions without industry-specific assumptions.
  - Test time-zone and boundary behavior deterministically.
  - Route: delegated direct.
  - Trigger evidence: non-trivial temporal domain behavior across multiple files.
  - Evidence: pending.

- [ ] **BKG-001 — Reserve capacity safely under concurrency**
  - Create bookings transactionally and prevent overbooking under simultaneous requests.
  - Add deterministic integration tests using real PostgreSQL concurrency semantics.
  - Route: delegated direct.
  - Trigger evidence: transactional behavior, persistence constraints, and concurrent integration tests.
  - Evidence: pending.

- [ ] **SEC-001 — Complete authentication and role authorization**
  - Integrate OAuth2/OIDC-compatible JWT resource-server authentication.
  - Enforce tenant membership, ownership, and role policies server-side.
  - Add security-focused integration tests.
  - Route: delegated direct.
  - Trigger evidence: security-sensitive multi-file implementation and tests.
  - Evidence: pending.

- [ ] **OPS-001 — Productionize and document deployment**
  - Add production-safe configuration, health/readiness behavior, metrics, structured logs, and deployment documentation.
  - Verify container image creation and deployment workflow.
  - Route: delegated direct.
  - Trigger evidence: coordinated runtime, observability, CI/CD, and documentation changes.
  - Evidence: pending.

## Progress

- Product model selected: generic multitenant SaaS.
- Delivery strategy selected: stacked PRs to `main`.
- FND-001 implementation and functional checks completed; work-unit commit pending.
- Current task: FND-001 closure.

## Verification Evidence

- RED: `mvn test` failed at test compilation with `cannot find symbol: class BookingPlatformApplication` before the application entry point existed.
- GREEN: `mvnw.cmd test` completed with `BUILD SUCCESS`; 1 test, 0 failures, 0 errors, 0 skipped.
- Parent spot check: `mvnw.cmd test` completed with `BUILD SUCCESS`; 1 test, 0 failures, 0 errors, 0 skipped.
- Packaging: `mvnw.cmd package` completed with `BUILD SUCCESS` and produced the executable JAR.
- Local infrastructure: `docker compose config --quiet` exited with code 0.
- Limitation: the PostgreSQL container was not started; database behavior remains for TEN-001.
- Limitation: the current context test excludes database auto-configuration for deterministic foundation verification.

## Next Step

Create the FND-001 work-unit commit, record its identity and review disposition, then begin TEN-001.
