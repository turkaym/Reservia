package com.portfolio.booking.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.portfolio.booking.availability.AvailabilityService;
import com.portfolio.booking.availability.AvailabilityService.WeeklyWindow;
import com.portfolio.booking.BookingPlatformApplication;
import com.portfolio.booking.booking.BookingService;
import com.portfolio.booking.catalog.CatalogService;
import com.portfolio.booking.tenant.TenantMembershipService;
import com.portfolio.booking.tenant.TenantRole;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest(classes = BookingPlatformApplication.class, properties = {
        "spring.security.oauth2.resourceserver.jwt.issuer-uri=https://issuer.example.test",
        "spring.security.oauth2.resourceserver.jwt.audiences=booking-api"
})
@Import(SecurityAuthorizationIntegrationTests.TestEndpointConfiguration.class)
@Testcontainers
class SecurityAuthorizationIntegrationTests {

    private static final String ADMIN = "admin-principal";
    private static final String MEMBER = "member-principal";
    private static final Instant NINE = Instant.parse("2026-12-07T09:00:00Z");
    private static final Instant TEN = Instant.parse("2026-12-07T10:00:00Z");

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17-alpine");

    @DynamicPropertySource
    static void configurePostgres(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @MockitoBean
    JwtDecoder jwtDecoder;

    @Autowired WebApplicationContext context;
    @Autowired TenantMembershipService memberships;
    @Autowired CatalogService catalog;
    @Autowired AvailabilityService availability;
    @Autowired BookingService bookings;
    @Autowired JdbcTemplate jdbc;
    @Autowired OAuth2TokenValidator<Jwt> jwtValidator;

    MockMvc mvc;

    @BeforeEach
    void configureMockMvc() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void unauthenticatedProtectedRequestReturnsUnauthorized() throws Exception {
        mvc.perform(post("/test/security/tenants/{tenantId}/services", UUID.randomUUID())
                        .param("name", "Consultation"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void principalWithoutMembershipReceivesForbiddenWithoutMutation() throws Exception {
        UUID tenantId = createTenantAs(ADMIN, "Northwind");
        long servicesBefore = count("service_offerings", tenantId);

        mvc.perform(post("/test/security/tenants/{tenantId}/services", tenantId)
                        .param("name", "Forged service")
                        .with(jwt().jwt(token -> token.subject("outsider"))))
                .andExpect(status().isForbidden());

        assertThat(count("service_offerings", tenantId)).isEqualTo(servicesBefore);
    }

    @Test
    void memberCannotPerformAdminConfigurationOrMembershipMutations() throws Exception {
        UUID tenantId = createTenantAs(ADMIN, "Northwind");
        UUID resourceId = catalog.createBookableResource(tenantId, "Room 1");
        UUID membershipId = memberships.addMembership(tenantId, MEMBER, TenantRole.MEMBER);
        authenticate(MEMBER);

        mvc.perform(post("/test/security/tenants/{tenantId}/services", tenantId)
                        .param("name", "Consultation")
                        .with(jwt().jwt(token -> token.subject(MEMBER))))
                .andExpect(status().isForbidden());
        authenticate(MEMBER);
        assertThatExceptionOfType(AccessDeniedException.class)
                .isThrownBy(() -> availability.configureSchedule(
                        tenantId,
                        resourceId,
                        ZoneId.of("UTC"),
                        List.of(new WeeklyWindow(
                                DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(10, 0)))));
        assertThatExceptionOfType(AccessDeniedException.class)
                .isThrownBy(() -> memberships.addMembership(
                        tenantId, "another-member", TenantRole.MEMBER));
        assertThatExceptionOfType(AccessDeniedException.class)
                .isThrownBy(() -> memberships.findMembership(tenantId, membershipId));
    }

    @Test
    void adminCanPerformConfigurationAndMembershipMutations() {
        UUID tenantId = createTenantAs(ADMIN, "Northwind");

        UUID resourceId = catalog.createBookableResource(tenantId, "Room 1");
        UUID membershipId = memberships.addMembership(tenantId, MEMBER, TenantRole.MEMBER);
        availability.configureSchedule(
                tenantId,
                resourceId,
                ZoneId.of("UTC"),
                List.of(new WeeklyWindow(
                        DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(12, 0))));

        assertThat(memberships.findMembership(tenantId, membershipId))
                .hasValueSatisfying(membership -> assertThat(membership.role())
                        .isEqualTo(TenantRole.MEMBER));
        assertThat(count("weekly_availability_windows", tenantId)).isOne();
    }

    @Test
    void adminAndMemberCanReadOperationsAndCreateBookings() {
        BookingFixture fixture = bookingFixture();

        assertThat(catalog.findEligibleResources(fixture.tenantId(), fixture.serviceId()))
                .extracting(CatalogService.BookableResourceView::id)
                .containsExactly(fixture.resourceId());

        authenticate(MEMBER);
        assertThat(availability.findAvailability(
                        fixture.tenantId(), fixture.resourceId(), NINE, TEN))
                .isNotEmpty();
        assertThat(bookings.createBooking(
                                fixture.tenantId(),
                                fixture.serviceId(),
                                fixture.resourceId(),
                                NINE,
                                TEN)
                        .tenantId())
                .isEqualTo(fixture.tenantId());
    }

    @Test
    void tenantCreatorBecomesInitialAdminAtomically() {
        UUID tenantId = createTenantAs(ADMIN, "Northwind");

        assertThat(jdbc.queryForObject(
                        "select role from tenant_memberships where tenant_id = ? and external_principal_id = ?",
                        String.class,
                        tenantId,
                        ADMIN))
                .isEqualTo("ADMIN");
        assertThat(count("tenant_memberships", tenantId)).isOne();

        authenticate("x".repeat(256));
        assertThatThrownBy(() -> memberships.createTenant("Invalid owner"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(jdbc.queryForObject(
                        "select count(*) from tenants where display_name = 'Invalid owner'",
                        Long.class))
                .isZero();
    }

    @Test
    void forgedTenantAndRoleClaimsCannotGrantCrossTenantAccess() throws Exception {
        UUID northwind = createTenantAs(ADMIN, "Northwind");
        catalog.createServiceOffering(northwind, "Consultation");
        UUID contoso = createTenantAs("contoso-admin", "Contoso");
        long northwindServices = count("service_offerings", northwind);

        mvc.perform(post("/test/security/tenants/{tenantId}/services", northwind)
                        .param("name", "Forged service")
                        .with(jwt().jwt(token -> token
                                .subject("contoso-admin")
                                .claim("tenant_id", northwind.toString())
                                .claim("roles", List.of("ADMIN")))))
                .andExpect(status().isForbidden());

        assertThat(count("service_offerings", northwind)).isEqualTo(northwindServices);
        assertThat(count("tenant_memberships", contoso)).isOne();
    }

    @Test
    void configuredJwtValidatorRejectsAudienceMismatch() {
        Jwt token = Jwt.withTokenValue("token")
                .header("alg", "none")
                .issuer("https://issuer.example.test")
                .subject(ADMIN)
                .audience(List.of("different-api"))
                .issuedAt(Instant.now().minusSeconds(60))
                .expiresAt(Instant.now().plusSeconds(300))
                .build();

        assertThat(jwtValidator.validate(token).hasErrors()).isTrue();
    }

    private BookingFixture bookingFixture() {
        UUID tenantId = createTenantAs(ADMIN, "Booking tenant");
        UUID serviceId = catalog.createServiceOffering(tenantId, "Consultation");
        UUID resourceId = catalog.createBookableResource(tenantId, "Room 1");
        catalog.addEligibleResource(tenantId, serviceId, resourceId);
        availability.configureSchedule(
                tenantId,
                resourceId,
                ZoneId.of("UTC"),
                List.of(new WeeklyWindow(
                        DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(12, 0))));
        memberships.addMembership(tenantId, MEMBER, TenantRole.MEMBER);
        return new BookingFixture(tenantId, serviceId, resourceId);
    }

    private UUID createTenantAs(String subject, String name) {
        authenticate(subject);
        return memberships.createTenant(name);
    }

    private void authenticate(String subject) {
        Jwt token = Jwt.withTokenValue("test-token")
                .header("alg", "none")
                .subject(subject)
                .claims(claims -> claims.putAll(Map.of("roles", List.of("ADMIN"))))
                .build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(token, List.of()));
    }

    private long count(String table, UUID tenantId) {
        return jdbc.queryForObject(
                "select count(*) from " + table + " where tenant_id = ?", Long.class, tenantId);
    }

    private record BookingFixture(UUID tenantId, UUID serviceId, UUID resourceId) {}

    @TestConfiguration(proxyBeanMethods = false)
    static class TestEndpointConfiguration {

        @Bean
        SecurityTestController securityTestController(CatalogService catalog) {
            return new SecurityTestController(catalog);
        }
    }

    @RestController
    @RequestMapping("/test/security")
    static class SecurityTestController {

        private final CatalogService catalog;

        SecurityTestController(CatalogService catalog) {
            this.catalog = catalog;
        }

        @PostMapping("/tenants/{tenantId}/services")
        UUID createService(
                @PathVariable UUID tenantId,
                @RequestParam String name) {
            return catalog.createServiceOffering(tenantId, name);
        }
    }
}
