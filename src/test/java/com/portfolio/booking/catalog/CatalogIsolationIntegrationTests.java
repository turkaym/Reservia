package com.portfolio.booking.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static com.portfolio.booking.security.SecurityTestSupport.ADMIN;
import static com.portfolio.booking.security.SecurityTestSupport.authenticate;
import static com.portfolio.booking.security.SecurityTestSupport.clear;

import com.portfolio.booking.tenant.TenantMembershipService;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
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
class CatalogIsolationIntegrationTests {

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
    void catalogLookupsAreTenantScoped() {
        UUID northwind = memberships.createTenant("Northwind");
        UUID contoso = memberships.createTenant("Contoso");
        UUID serviceId = catalog.createServiceOffering(northwind, "Consultation");
        UUID resourceId = catalog.createBookableResource(northwind, "Room 1");

        assertThat(catalog.findServiceOffering(northwind, serviceId))
                .hasValueSatisfying(service -> assertThat(service.tenantId()).isEqualTo(northwind));
        assertThat(catalog.findBookableResource(northwind, resourceId))
                .hasValueSatisfying(resource -> assertThat(resource.tenantId()).isEqualTo(northwind));
        assertThat(catalog.findServiceOffering(contoso, serviceId)).isEmpty();
        assertThat(catalog.findBookableResource(contoso, resourceId)).isEmpty();
    }

    @Test
    void serviceCanHaveMultipleEligibleResourcesWithinItsTenant() {
        UUID tenantId = memberships.createTenant("Northwind");
        UUID serviceId = catalog.createServiceOffering(tenantId, "Haircut");
        UUID firstResource = catalog.createBookableResource(tenantId, "Alex");
        UUID secondResource = catalog.createBookableResource(tenantId, "Sam");

        catalog.addEligibleResource(tenantId, serviceId, firstResource);
        catalog.addEligibleResource(tenantId, serviceId, secondResource);

        assertThat(catalog.findEligibleResources(tenantId, serviceId))
                .extracting(CatalogService.BookableResourceView::id)
                .containsExactlyInAnyOrder(firstResource, secondResource);
    }

    @Test
    void crossTenantEligibilityIsRejectedWithoutPersistingARow() {
        UUID northwind = memberships.createTenant("Northwind");
        UUID contoso = memberships.createTenant("Contoso");
        UUID serviceId = catalog.createServiceOffering(northwind, "Court rental");
        UUID foreignResourceId = catalog.createBookableResource(contoso, "Court 2");

        assertThatIllegalArgumentException()
                .isThrownBy(() -> catalog.addEligibleResource(northwind, serviceId, foreignResourceId))
                .withMessage("Bookable resource not found for tenant: " + foreignResourceId);

        assertThatThrownBy(() -> jdbc.update("""
                insert into service_resource_eligibility (tenant_id, service_id, resource_id)
                values (?, ?, ?)
                """, northwind, serviceId, foreignResourceId))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(jdbc.queryForObject(
                """
                select count(*) from service_resource_eligibility
                where service_id = ? and resource_id = ?
                """,
                Integer.class,
                serviceId,
                foreignResourceId))
                .isZero();
    }
}
