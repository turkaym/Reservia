package com.portfolio.booking.availability;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static com.portfolio.booking.security.SecurityTestSupport.ADMIN;
import static com.portfolio.booking.security.SecurityTestSupport.authenticate;
import static com.portfolio.booking.security.SecurityTestSupport.clear;

import com.portfolio.booking.availability.AvailabilityService.DateException;
import com.portfolio.booking.availability.AvailabilityService.LocalWindow;
import com.portfolio.booking.availability.AvailabilityService.WeeklyWindow;
import com.portfolio.booking.catalog.CatalogService;
import com.portfolio.booking.tenant.TenantMembershipService;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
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
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest(properties = {
        "spring.security.oauth2.resourceserver.jwt.issuer-uri=https://issuer.example.test",
        "spring.security.oauth2.resourceserver.jwt.audiences=booking-api"
})
@Testcontainers
class AvailabilityPersistenceIntegrationTests {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17-alpine");

    @DynamicPropertySource
    static void configurePostgres(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    TenantMembershipService memberships;

    @Autowired
    CatalogService catalog;

    @Autowired
    AvailabilityService availability;

    @Autowired
    JdbcTemplate jdbc;

    @MockitoBean
    JwtDecoder jwtDecoder;

    @BeforeEach
    void authenticateAdmin() {
        authenticate(ADMIN);
    }

    @AfterEach
    void clearAuthentication() {
        clear();
    }

    @Test
    void scheduleAndExceptionPersistAndProduceTenantScopedIntervals() {
        UUID tenantId = memberships.createTenant("Northwind");
        UUID resourceId = catalog.createBookableResource(tenantId, "Room 1");
        availability.configureSchedule(
                tenantId,
                resourceId,
                ZoneId.of("America/New_York"),
                List.of(new WeeklyWindow(
                        DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(17, 0))));
        availability.replaceDateException(
                tenantId,
                resourceId,
                new DateException(
                        LocalDate.of(2026, 12, 7),
                        List.of(new LocalWindow(LocalTime.NOON, LocalTime.of(14, 0)))));

        assertThat(availability.findAvailability(
                        tenantId,
                        resourceId,
                        Instant.parse("2026-12-07T00:00:00Z"),
                        Instant.parse("2026-12-08T00:00:00Z")))
                .containsExactly(new AvailabilityService.Interval(
                        Instant.parse("2026-12-07T17:00:00Z"),
                        Instant.parse("2026-12-07T19:00:00Z")));
        assertThat(jdbc.queryForObject(
                        "select zone_id from availability_schedules where tenant_id = ? and resource_id = ?",
                        String.class,
                        tenantId,
                        resourceId))
                .isEqualTo("America/New_York");
    }

    @Test
    void reconfiguringScheduleCanReuseExistingDayAndStartTime() {
        UUID tenantId = memberships.createTenant("Schedule replacement");
        UUID resourceId = catalog.createBookableResource(tenantId, "Room 2");
        availability.configureSchedule(
                tenantId,
                resourceId,
                ZoneId.of("UTC"),
                List.of(new WeeklyWindow(
                        DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(12, 0))));

        availability.configureSchedule(
                tenantId,
                resourceId,
                ZoneId.of("UTC"),
                List.of(new WeeklyWindow(
                        DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(17, 0))));

        assertThat(jdbc.queryForObject(
                        "select end_time from weekly_availability_windows "
                                + "where tenant_id = ? and resource_id = ?",
                        LocalTime.class,
                        tenantId,
                        resourceId))
                .isEqualTo(LocalTime.of(17, 0));
    }

    @Test
    void replacingExceptionCanReuseExistingDate() {
        UUID tenantId = memberships.createTenant("Exception replacement");
        UUID resourceId = catalog.createBookableResource(tenantId, "Room 3");
        LocalDate date = LocalDate.of(2026, 12, 7);
        availability.configureSchedule(tenantId, resourceId, ZoneId.of("UTC"), List.of());
        availability.replaceDateException(
                tenantId,
                resourceId,
                new DateException(
                        date, List.of(new LocalWindow(LocalTime.of(9, 0), LocalTime.NOON))));

        availability.replaceDateException(
                tenantId,
                resourceId,
                new DateException(
                        date, List.of(new LocalWindow(LocalTime.NOON, LocalTime.of(17, 0)))));

        assertThat(availability.findAvailability(
                        tenantId,
                        resourceId,
                        Instant.parse("2026-12-07T00:00:00Z"),
                        Instant.parse("2026-12-08T00:00:00Z")))
                .containsExactly(new AvailabilityService.Interval(
                        Instant.parse("2026-12-07T12:00:00Z"),
                        Instant.parse("2026-12-07T17:00:00Z")));
    }

    @Test
    void crossTenantMutationsAreRejectedWithoutChangingPersistedRules() {
        UUID owner = memberships.createTenant("Northwind");
        UUID outsider = memberships.createTenant("Contoso");
        UUID resourceId = catalog.createBookableResource(owner, "Room 2");
        availability.configureSchedule(
                owner,
                resourceId,
                ZoneId.of("UTC"),
                List.of(new WeeklyWindow(
                        DayOfWeek.TUESDAY, LocalTime.of(9, 0), LocalTime.of(10, 0))));

        assertThatIllegalArgumentException()
                .isThrownBy(() -> availability.configureSchedule(
                        outsider,
                        resourceId,
                        ZoneId.of("UTC"),
                        List.of(new WeeklyWindow(
                                DayOfWeek.TUESDAY, LocalTime.of(12, 0), LocalTime.of(13, 0)))))
                .withMessageContaining("not found");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> availability.replaceDateException(
                        outsider,
                        resourceId,
                        new DateException(LocalDate.of(2026, 12, 8), List.of())))
                .withMessageContaining("not found");
        assertThat(availability.findAvailability(
                        outsider,
                        resourceId,
                        Instant.parse("2026-12-08T00:00:00Z"),
                        Instant.parse("2026-12-09T00:00:00Z")))
                .isEmpty();
        assertThat(jdbc.queryForObject(
                        "select count(*) from weekly_availability_windows where tenant_id = ? and resource_id = ?",
                        Integer.class,
                        owner,
                        resourceId))
                .isOne();
        assertThat(jdbc.queryForObject(
                        "select count(*) from availability_date_exceptions where tenant_id = ? and resource_id = ?",
                        Integer.class,
                        owner,
                        resourceId))
                .isZero();
    }
}
