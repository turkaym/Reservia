package com.portfolio.booking.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static com.portfolio.booking.security.SecurityTestSupport.ADMIN;
import static com.portfolio.booking.security.SecurityTestSupport.authenticate;
import static com.portfolio.booking.security.SecurityTestSupport.clear;

import com.portfolio.booking.availability.AvailabilityService;
import com.portfolio.booking.availability.AvailabilityService.WeeklyWindow;
import com.portfolio.booking.booking.BookingService.BookingConflictException;
import com.portfolio.booking.booking.BookingService.BookingResult;
import com.portfolio.booking.catalog.CatalogService;
import com.portfolio.booking.tenant.TenantMembershipService;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.locks.LockSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest(properties = {
        "spring.security.oauth2.resourceserver.jwt.issuer-uri=https://issuer.example.test",
        "spring.security.oauth2.resourceserver.jwt.audiences=booking-api"
})
@Testcontainers
class BookingConcurrencyIntegrationTests {

    private static final Instant NINE = Instant.parse("2026-12-07T09:00:00Z");
    private static final Instant TEN = Instant.parse("2026-12-07T10:00:00Z");
    private static final Instant ELEVEN = Instant.parse("2026-12-07T11:00:00Z");

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17-alpine");

    @DynamicPropertySource
    static void configurePostgres(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired TenantMembershipService memberships;
    @Autowired CatalogService catalog;
    @Autowired AvailabilityService availability;
    @Autowired BookingService bookings;
    @Autowired TransactionTemplate transactions;
    @Autowired JdbcTemplate jdbc;

    @MockitoBean JwtDecoder jwtDecoder;

    private final ExecutorService executor = Executors.newFixedThreadPool(2);

    @BeforeEach
    void authenticateAdmin() {
        authenticate(ADMIN);
    }

    @AfterEach
    void stopExecutor() {
        executor.shutdownNow();
        clear();
    }

    @Test
    void simultaneousOverlappingRequestsProduceOneBookingAndOneDomainConflict() throws Exception {
        Fixture fixture = fixture("Concurrent tenant", "Consultation", "Room 1");
        CountDownLatch firstFlushed = new CountDownLatch(1);
        CountDownLatch releaseFirst = new CountDownLatch(1);
        CountDownLatch secondStarted = new CountDownLatch(1);

        Future<BookingResult> first = executor.submit(() -> transactions.execute(status -> {
            authenticate(ADMIN);
            BookingResult result = bookings.createBooking(
                    fixture.tenantId(), fixture.serviceId(), fixture.resourceId(), NINE, TEN);
            firstFlushed.countDown();
            await(releaseFirst);
            return result;
        }));
        assertThat(firstFlushed.await(10, TimeUnit.SECONDS)).isTrue();

        Future<BookingResult> second = executor.submit(() -> transactions.execute(status -> {
            authenticate(ADMIN);
            jdbc.queryForObject(
                    "select set_config('application_name', 'booking-contender', true)", String.class);
            secondStarted.countDown();
            return bookings.createBooking(
                    fixture.tenantId(),
                    fixture.serviceId(),
                    fixture.resourceId(),
                    NINE.plus(Duration.ofMinutes(30)),
                    TEN.plus(Duration.ofMinutes(30)));
        }));
        assertThat(secondStarted.await(10, TimeUnit.SECONDS)).isTrue();
        assertThat(waitUntilContenderIsBlocked()).isTrue();
        assertThat(second.isDone()).isFalse();

        releaseFirst.countDown();

        BookingResult successful = first.get(10, TimeUnit.SECONDS);
        assertThatThrownBy(() -> get(second))
                .isInstanceOf(ExecutionException.class)
                .hasCauseInstanceOf(BookingConflictException.class)
                .hasMessageContaining("Booking conflicts with an existing reservation");
        assertThat(successful.tenantId()).isEqualTo(fixture.tenantId());
        assertThat(jdbc.queryForObject(
                        "select count(*) from bookings where tenant_id = ? and resource_id = ?",
                        Integer.class,
                        fixture.tenantId(),
                        fixture.resourceId()))
                .isOne();
        assertThat(jdbc.queryForObject(
                        "select id from bookings where tenant_id = ? and resource_id = ?",
                        UUID.class,
                        fixture.tenantId(),
                        fixture.resourceId()))
                .isEqualTo(successful.id());
    }

    @Test
    void adjacentHalfOpenBookingsBothPersist() {
        Fixture fixture = fixture("Adjacent tenant", "Court rental", "Court 1");

        BookingResult first = bookings.createBooking(
                fixture.tenantId(), fixture.serviceId(), fixture.resourceId(), NINE, TEN);
        BookingResult second = bookings.createBooking(
                fixture.tenantId(), fixture.serviceId(), fixture.resourceId(), TEN, ELEVEN);

        assertThat(first).isEqualTo(new BookingResult(
                first.id(), fixture.tenantId(), fixture.serviceId(), fixture.resourceId(), NINE, TEN));
        assertThat(second).isEqualTo(new BookingResult(
                second.id(), fixture.tenantId(), fixture.serviceId(), fixture.resourceId(), TEN, ELEVEN));
        assertThat(jdbc.queryForObject(
                        "select count(*) from bookings where tenant_id = ? and resource_id = ?",
                        Integer.class,
                        fixture.tenantId(),
                        fixture.resourceId()))
                .isEqualTo(2);
    }

    @Test
    void intervalOutsideDerivedAvailabilityIsRejected() {
        Fixture fixture = fixture("Availability tenant", "Session", "Studio 1");

        assertThatIllegalArgumentException()
                .isThrownBy(() -> bookings.createBooking(
                        fixture.tenantId(),
                        fixture.serviceId(),
                        fixture.resourceId(),
                        NINE.minus(Duration.ofMinutes(30)),
                        TEN))
                .withMessage("Requested interval is not available");
        assertThat(bookingCount(fixture.tenantId())).isZero();
    }

    @Test
    void crossTenantServiceAndResourceUseIsRejectedWithoutPersistence() {
        Fixture owner = fixture("Owner tenant", "Treatment", "Room A");
        UUID outsider = memberships.createTenant("Outsider tenant");

        assertThatIllegalArgumentException()
                .isThrownBy(() -> bookings.createBooking(
                        outsider, owner.serviceId(), owner.resourceId(), NINE, TEN))
                .withMessage("Service and resource are not eligible for tenant");
        assertThat(bookingCount(outsider)).isZero();
    }

    @Test
    void identifiersAndIntervalOrderAreValidatedBeforePersistence() {
        Fixture fixture = fixture("Validation tenant", "Coaching", "Desk 1");

        assertThatThrownBy(() -> bookings.createBooking(
                        null, fixture.serviceId(), fixture.resourceId(), NINE, TEN))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("tenantId");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> bookings.createBooking(
                        fixture.tenantId(), fixture.serviceId(), fixture.resourceId(), TEN, TEN))
                .withMessage("startAt must be before endAt");
        assertThat(bookingCount(fixture.tenantId())).isZero();
    }

    private Fixture fixture(String tenantName, String serviceName, String resourceName) {
        UUID tenantId = memberships.createTenant(tenantName);
        UUID serviceId = catalog.createServiceOffering(tenantId, serviceName);
        UUID resourceId = catalog.createBookableResource(tenantId, resourceName);
        catalog.addEligibleResource(tenantId, serviceId, resourceId);
        availability.configureSchedule(
                tenantId,
                resourceId,
                ZoneId.of("UTC"),
                List.of(new WeeklyWindow(
                        DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(12, 0))));
        return new Fixture(tenantId, serviceId, resourceId);
    }

    private boolean waitUntilContenderIsBlocked() {
        Instant deadline = Instant.now().plusSeconds(10);
        while (Instant.now().isBefore(deadline)) {
            Integer blocked = jdbc.queryForObject("""
                    select count(*)
                    from pg_stat_activity
                    where application_name = 'booking-contender'
                      and wait_event_type = 'Lock'
                      and query like 'insert into bookings%'
                    """, Integer.class);
            if (blocked != null && blocked == 1) {
                return true;
            }
            LockSupport.parkNanos(Duration.ofMillis(10).toNanos());
        }
        return false;
    }

    private int bookingCount(UUID tenantId) {
        return jdbc.queryForObject(
                "select count(*) from bookings where tenant_id = ?", Integer.class, tenantId);
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Timed out waiting for test coordination");
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted during test coordination", exception);
        }
    }

    private static BookingResult get(Future<BookingResult> future)
            throws InterruptedException, ExecutionException, TimeoutException {
        return future.get(10, TimeUnit.SECONDS);
    }

    private record Fixture(UUID tenantId, UUID serviceId, UUID resourceId) {}
}
