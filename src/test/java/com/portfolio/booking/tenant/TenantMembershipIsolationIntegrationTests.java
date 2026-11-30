package com.portfolio.booking.tenant;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@Testcontainers
class TenantMembershipIsolationIntegrationTests {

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

    @Test
    void tenantScopedLookupCannotReturnAnotherTenantsMembership() {
        UUID northwind = memberships.createTenant("Northwind");
        UUID contoso = memberships.createTenant("Contoso");
        UUID northwindMembership = memberships.addMembership(
                northwind, "oidc|northwind-admin", TenantRole.ADMIN);
        UUID contosoMembership = memberships.addMembership(
                contoso, "oidc|contoso-admin", TenantRole.ADMIN);

        assertThat(memberships.findMembership(northwind, northwindMembership))
                .hasValueSatisfying(membership -> {
                    assertThat(membership.tenantId()).isEqualTo(northwind);
                    assertThat(membership.externalPrincipalId()).isEqualTo("oidc|northwind-admin");
                    assertThat(membership.role()).isEqualTo(TenantRole.ADMIN);
                });
        assertThat(memberships.findMembership(contoso, northwindMembership)).isEmpty();
        assertThat(memberships.findMembership(northwind, contosoMembership)).isEmpty();
    }
}
