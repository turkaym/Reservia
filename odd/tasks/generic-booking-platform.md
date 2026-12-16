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
- Model service-resource eligibility as many-to-many within one tenant; booking-time assignment belongs to later availability and booking slices.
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

- [x] **FND-001 — Bootstrap the executable foundation**
  - Initialize Git with `main` and create a feature branch.
  - Create a Java/Spring Boot Maven application with PostgreSQL, Flyway, validation, security, Actuator, and test dependencies.
  - Add containerized local PostgreSQL configuration, CI, baseline configuration, and architecture-focused README.
  - Prove the application context starts through an automated test.
  - Route: delegated direct.
  - Trigger evidence: the work creates multiple non-trivial build, runtime, CI, documentation, and test files.
  - Checks: Maven test suite; Maven package; Docker Compose configuration validation when Docker is available.
  - Rollback boundary: remove the bootstrap files and initial Git work-unit commit without affecting domain behavior.
  - Evidence: committed as `3d71749`. RED: `mvn test` failed because `BookingPlatformApplication` did not exist. GREEN: `mvnw.cmd test` passed with 1 test. Package build passed. Docker Compose configuration validation passed. Native high-risk review `review-ea323dac600037cb` was approved and acknowledged; five warnings remain informational follow-up work.

- [x] **TEN-001 — Establish tenant ownership and isolation primitives**
  - Model tenants and memberships with explicit tenant-scoped repository contracts.
  - Add migrations and integration tests proving cross-tenant access is rejected.
  - Route: delegated direct.
  - Trigger evidence: coordinated domain, persistence, security, migration, and test changes.
  - Checks: Maven test suite; Maven package; PostgreSQL Testcontainers isolation scenario.
  - Rollback boundary: remove the tenant capability package, `V1__create_tenant_ownership.sql`, and its focused integration test without affecting foundation behavior.
  - Evidence: committed as `d2dc82a`. RED: `mvnw.cmd test` failed at test compilation because `TenantMembershipService` and `TenantRole` did not exist. GREEN: `mvnw.cmd test` passed with 2 tests, including a PostgreSQL Testcontainers scenario proving an owning tenant can read its membership while two cross-tenant lookups return empty. Package build passed. Parent spot check passed. Native assessment: medium risk, `under_budget`; review remains pending for the accumulated slice from `3d71749`.

- [x] **CAT-001 — Configure services and bookable resources**
  - Add tenant-scoped service and resource management with validated many-to-many eligibility.
  - Prove tenant isolation and reject cross-tenant eligibility through PostgreSQL integration tests.
  - Keep REST exposure behind the future authenticated security boundary rather than introducing temporary authentication.
  - Route: delegated direct.
  - Trigger evidence: coordinated API, application, domain, persistence, and test changes.
  - Checks: Maven test suite; Maven package; PostgreSQL Testcontainers tenant-isolation and cross-tenant eligibility scenarios.
  - Rollback boundary: remove the catalog capability package, `V2__create_service_catalog.sql`, and its focused integration test without affecting tenant ownership behavior.
  - Evidence: committed as `46f600b`. RED: `mvnw.cmd test` failed at test compilation with 2 missing-symbol errors for `CatalogService`. GREEN: `mvnw.cmd test` passed with 5 tests, including 3 PostgreSQL catalog scenarios proving tenant-scoped lookup, multiple eligible resources, and deterministic cross-tenant rejection at both application and database boundaries without an eligibility row. Package build and parent spot check passed. Native medium-risk review `review-d31b9d2324b2bb13` was approved and acknowledged; name-length validation and stable eligible-resource ordering remain informational follow-ups.

- [x] **AVL-001 — Define reusable availability rules**
  - Represent recurring availability and exceptions without industry-specific assumptions.
  - Test time-zone and boundary behavior deterministically.
  - Route: delegated direct.
  - Trigger evidence: non-trivial temporal domain behavior across multiple files.
  - Checks: Maven test suite; Maven package; focused pure recurrence, half-open boundary, exception, adjacency, and DST tests; PostgreSQL Testcontainers persistence and tenant-isolation scenarios.
  - Rollback boundary: remove the availability capability package, `V3__create_availability_rules.sql`, and its focused tests without affecting catalog behavior.
  - Evidence: implemented in `52432d9` and corrected in `44452c8`. RED: `mvnw.cmd test` failed at test compilation with 30 missing-symbol errors for `AvailabilityService`, its value types, and `AvailabilityCalculator`. GREEN: `mvnw.cmd test` passed with 13 tests, including 6 pure temporal tests and 2 PostgreSQL availability scenarios; Flyway applied V1-V3 against PostgreSQL 17.12. Native review found two JPA delete/insert ordering defects; focused PostgreSQL regressions reproduced both as SQLSTATE `23505`, and explicit flush boundaries resolved them. The focused suite, full 15-test suite, and package build passed. The provider-issued targeted validator was unavailable in the runtime, so the user disabled receipt-driven development for this clone; ordinary assessment recorded medium risk and `under_budget`.

- [x] **BKG-001 — Reserve capacity safely under concurrency**
  - Create bookings transactionally and prevent overbooking under simultaneous requests.
  - Add deterministic integration tests using real PostgreSQL concurrency semantics.
  - Route: delegated direct.
  - Trigger evidence: transactional behavior, persistence constraints, and concurrent integration tests.
  - Evidence: committed as `721711c`. RED: `mvnw.cmd -Dtest=BookingConcurrencyIntegrationTests test` failed at test compilation with 14 missing-symbol errors for the not-yet-implemented booking capability. GREEN: the focused PostgreSQL 17.12 suite passed 5 tests, including an observed database lock wait before releasing the first transaction, one SQLSTATE `23P01` domain conflict, one persisted winner, adjacent half-open bookings, availability rejection, tenant isolation, and input validation. The full 20-test suite, package build, and parent focused spot check passed. Ordinary assessment classified the 461-line work unit as medium risk with `slice_budget_reached`; receipt-driven development remains disabled for this clone.

- [x] **SEC-001 — Complete authentication and role authorization**
  - Integrate OAuth2/OIDC-compatible JWT resource-server authentication.
  - Enforce tenant membership, ownership, and role policies server-side.
  - Add security-focused integration tests.
  - Route: delegated direct.
  - Trigger evidence: security-sensitive multi-file implementation and tests.
  - Evidence: committed as `674f070`. RED: the focused 8-test suite failed with 8 errors because no configured `OAuth2TokenValidator<Jwt>` bean existed. GREEN: the focused PostgreSQL security suite passed 8 tests covering HTTP 401/403 behavior, database roles, atomic tenant bootstrap, operational access, forged claims, and audience rejection. Independent verification found and corrected a MEMBER membership-read authorization defect; the scoped validator passed 9 tests. The full 28-test suite, package build, and parent focused spot check passed. Real issuer discovery/JWK retrieval remains a documented follow-up because tests intentionally use a mocked decoder.

- [x] **OPS-001 — Productionize and document deployment**
  - Add production-safe configuration, health/readiness behavior, metrics, structured logs, and deployment documentation.
  - Verify container image creation and deployment workflow.
  - Route: bounded direct.
  - Trigger evidence: coordinated runtime, observability, CI/CD, and documentation changes.
  - Evidence: committed as `361bc4d`. RED focused test failed with 4 ApplicationContext errors because the decoder attempted issuer discovery at `issuer.example.test` despite an explicit JWK Set URI. GREEN focused suite passed 4 tests against PostgreSQL 17.12 with an in-process JWK endpoint. Full suite passed 32 tests, preserving the prior 28; package and Compose validation passed. The digest-pinned multi-stage image built, declared `10001:10001`, and passed a read-only smoke run against PostgreSQL 18.1: Flyway applied V1-V4, both probes returned `UP`, anonymous metrics returned HTTP 401, ECS service fields were present, and cleanup removed all smoke resources. Independent verification found no blockers; root-qualified image users and local environment files received additional CI/build-context hardening. Render deployment was not performed.

## Progress

- Product model selected: generic multitenant SaaS.
- Delivery strategy selected: stacked PRs to `main`.
- FND-001 completed in work-unit commit `3d71749`; native review approved and acknowledged.
- TEN-001 completed in work-unit commit `d2dc82a`; native assessment recorded as medium risk and under budget.
- CAT-001 completed in work-unit commit `46f600b`; native review approved and acknowledged.
- AVL-001 completed in commits `52432d9` and `44452c8`; receipt-driven review was disabled for this clone after its targeted validator proved unavailable.
- BKG-001 completed in work-unit commit `721711c`; remote delivery is pending.
- SEC-001 completed in work-unit commit `674f070`; remote delivery is pending.
- OPS-001 completed in work-unit commit `361bc4d`; remote delivery is pending.

## Verification Evidence

- RED: `mvn test` failed at test compilation with `cannot find symbol: class BookingPlatformApplication` before the application entry point existed.
- GREEN: `mvnw.cmd test` completed with `BUILD SUCCESS`; 1 test, 0 failures, 0 errors, 0 skipped.
- Parent spot check: `mvnw.cmd test` completed with `BUILD SUCCESS`; 1 test, 0 failures, 0 errors, 0 skipped.
- Packaging: `mvnw.cmd package` completed with `BUILD SUCCESS` and produced the executable JAR.
- Local infrastructure: `docker compose config --quiet` exited with code 0.
- FND-001 limitation resolved by TEN-001: PostgreSQL persistence now runs through Testcontainers.
- Limitation: the current context test excludes database auto-configuration for deterministic foundation verification.
- TEN-001 RED: `mvnw.cmd test` failed at test compilation with 4 missing-symbol errors for the not-yet-implemented tenant capability.
- TEN-001 GREEN: `mvnw.cmd test` completed with `BUILD SUCCESS`; 2 tests, 0 failures, 0 errors, 0 skipped.
- TEN-001 persistence: Flyway applied migration V1 to PostgreSQL 17.12 before Hibernate validation; the isolation scenario passed against the migrated schema.
- TEN-001 packaging: `mvnw.cmd package` completed with `BUILD SUCCESS`, reran 2 passing tests, and produced the executable JAR.
- CAT-001 RED: `mvnw.cmd test` failed at test compilation with 2 missing-symbol errors for the not-yet-implemented `CatalogService`.
- CAT-001 GREEN: `mvnw.cmd test` completed with `BUILD SUCCESS`; 5 tests, 0 failures, 0 errors, 0 skipped.
- CAT-001 persistence: Flyway applied migrations V1 and V2 to PostgreSQL 17.12; composite tenant-scoped foreign keys rejected a direct cross-tenant eligibility insert.
- CAT-001 packaging: `mvnw.cmd package` completed with `BUILD SUCCESS`, reran 5 passing tests, and produced the executable JAR.
- AVL-001 RED: `mvnw.cmd test` failed at test compilation with 30 missing-symbol errors for the not-yet-implemented availability capability.
- AVL-001 GREEN: `mvnw.cmd test` completed with `BUILD SUCCESS`; 13 tests, 0 failures, 0 errors, 0 skipped.
- AVL-001 temporal coverage: 6 pure tests prove weekly recurrence, half-open clipping, closed and overriding exceptions, adjacent-window acceptance with overlap rejection, and explicit DST gap/overlap resolution.
- AVL-001 persistence: Flyway applied migrations V1-V3 to PostgreSQL 17.12; 2 Testcontainers scenarios proved schedule and exception persistence plus cross-tenant query and mutation isolation without data changes.
- AVL-001 packaging: `mvnw.cmd package` completed with `BUILD SUCCESS`, reran 13 passing tests, and produced the executable JAR.
- AVL-001 correction RED: focused PostgreSQL tests reproduced schedule reconfiguration and same-date exception replacement failures with SQLSTATE `23505` against `uq_weekly_window_start` and `uq_availability_exception_date`.
- AVL-001 correction GREEN: explicit repository flush boundaries made both replacements deterministic; the focused suite passed 4 tests, the full suite passed 15 tests, and `mvnw.cmd package` succeeded.
- AVL-001 correction assessment: medium risk, 67 changed lines, `under_budget`; receipt-driven development is clone-locally disabled at the user's request after the provider-issued targeted validator was unavailable.
- BKG-001 RED: `mvnw.cmd -Dtest=BookingConcurrencyIntegrationTests test` failed at test compilation with 14 missing-symbol errors for `BookingService`, `BookingResult`, and `BookingConflictException`.
- BKG-001 focused GREEN: `mvnw.cmd -Dtest=BookingConcurrencyIntegrationTests test` completed with `BUILD SUCCESS`; 5 tests, 0 failures, 0 errors, 0 skipped against PostgreSQL 17.12.
- BKG-001 concurrency proof: transaction A flushed and remained open, transaction B was observed in PostgreSQL `pg_stat_activity` waiting on a lock at the booking insert, then A committed and B surfaced SQLSTATE `23P01`; exactly one booking row persisted.
- BKG-001 full suite: `mvnw.cmd test` completed with `BUILD SUCCESS`; 20 tests, 0 failures, 0 errors, 0 skipped.
- BKG-001 packaging: `mvnw.cmd package` completed with `BUILD SUCCESS`, reran 20 passing tests, and produced the executable JAR.
- BKG-001 parent spot check: the focused PostgreSQL suite passed 5 tests after the work-unit implementation.
- BKG-001 assessment: medium risk, 461 changed lines, `slice_budget_reached`; receipt-driven development remains clone-locally disabled.
- SEC-001 RED: `mvnw.cmd -Dtest=SecurityAuthorizationIntegrationTests test` failed with 8 errors because no `OAuth2TokenValidator<Jwt>` bean was configured.
- SEC-001 focused GREEN: `mvnw.cmd -Dtest=SecurityAuthorizationIntegrationTests test` passed 8 tests against PostgreSQL 17.12 with no external identity provider.
- SEC-001 full suite: `mvnw.cmd test` completed with `BUILD SUCCESS`; 28 tests, 0 failures, 0 errors, 0 skipped.
- SEC-001 packaging: `mvnw.cmd package` completed with `BUILD SUCCESS`, reran 28 passing tests, and produced the executable JAR.
- SEC-001 whitespace validation: `git diff --check` exited with code 0 and no output.
- SEC-001 independent verification: the initial high-risk audit found MEMBER could read membership records; a RED regression reproduced the defect, ADMIN-only authorization corrected it, and scoped validation passed 9 tests.
- SEC-001 parent spot check: the focused PostgreSQL security suite passed 8 tests after the correction.
- SEC-001 assessment: high risk across 18 paths and 620 changed lines because the work touches authentication and authorization; receipt-driven development remains clone-locally disabled.
- SEC-001 follow-up: production issuer discovery, JWK retrieval, and decoder-to-validator integration require environment-level verification against the selected identity provider.
- OPS-001 RED: `mvnw.cmd -Dtest=OperationalEndpointsIntegrationTests test` failed with 4 errors because `SecurityConfiguration` ignored the explicit JWK Set URI and attempted external issuer metadata discovery.
- OPS-001 focused GREEN: `mvnw.cmd -Dtest=OperationalEndpointsIntegrationTests test` passed 4 tests proving public probe composition, authenticated Prometheus access, anonymous metrics rejection, and issuer/audience validation through a controlled JWK endpoint.
- OPS-001 full suite: `mvnw.cmd test` completed with `BUILD SUCCESS`; 32 tests, 0 failures, 0 errors, 0 skipped, preserving the previous 28 tests.
- OPS-001 packaging and configuration: `mvnw.cmd package` succeeded and `docker compose config --quiet` exited with code 0.
- OPS-001 image: `docker build --tag reservia:ops-verification .` succeeded from digest-pinned Java 21.0.9+10 images; inspection returned `10001:10001`.
- OPS-001 smoke: the image ran read-only against PostgreSQL 18.1, Flyway applied V1-V4, liveness and readiness returned `UP`, anonymous Prometheus returned HTTP 401, and trap-equivalent cleanup removed both containers and the network.
- OPS-001 deployment boundary: `render.yaml` was checked against the current Render Blueprint schema, but no Render resources were created and no deployment was attempted.
- OPS-001 independent verification: no blockers; root-qualified image-user checks and `.env`/`*.local` Docker-context exclusions were hardened and structurally verified.
- OPS-001 parent spot check: Compose validation and whitespace checks passed after hardening.
- OPS-001 assessment: high risk across 12 paths and 485 changed lines because CI crosses shell/process boundaries; receipt-driven development remains clone-locally disabled.

## Next Step

Deliver work-unit commit `361bc4d`, then perform the first authorized Render deployment as a separate operational action.
