package com.portfolio.booking.tenant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "tenant_memberships")
class TenantMembership {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @Column(name = "external_principal_id", nullable = false, length = 255)
    private String externalPrincipalId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private TenantRole role;

    protected TenantMembership() {
    }

    TenantMembership(UUID id, Tenant tenant, String externalPrincipalId, TenantRole role) {
        this.id = id;
        this.tenant = tenant;
        this.externalPrincipalId = externalPrincipalId;
        this.role = role;
    }

    UUID id() {
        return id;
    }

    UUID tenantId() {
        return tenant.id();
    }

    String externalPrincipalId() {
        return externalPrincipalId;
    }

    TenantRole role() {
        return role;
    }
}
