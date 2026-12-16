package com.portfolio.booking.tenant;

import com.portfolio.booking.security.AuthenticatedPrincipal;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;

public class TenantMembershipService {

    private final TenantRepository tenants;
    private final TenantMembershipRepository memberships;

    TenantMembershipService(TenantRepository tenants, TenantMembershipRepository memberships) {
        this.tenants = tenants;
        this.memberships = memberships;
    }

    @Transactional
    public UUID createTenant(String displayName) {
        UUID tenantId = UUID.randomUUID();
        Tenant tenant = tenants.save(new Tenant(tenantId, requireText(displayName, "displayName")));
        memberships.save(new TenantMembership(
                UUID.randomUUID(),
                tenant,
                AuthenticatedPrincipal.currentId(),
                TenantRole.ADMIN));
        return tenantId;
    }

    @Transactional
    @PreAuthorize("@tenantAuthorization.hasRole(#tenantId, T(com.portfolio.booking.tenant.TenantRole).ADMIN)")
    public UUID addMembership(UUID tenantId, String externalPrincipalId, TenantRole role) {
        Tenant tenant = tenants.findById(Objects.requireNonNull(tenantId, "tenantId"))
                .orElseThrow(() -> new IllegalArgumentException("Tenant not found: " + tenantId));
        UUID membershipId = UUID.randomUUID();
        memberships.save(new TenantMembership(
                membershipId,
                tenant,
                requireText(externalPrincipalId, "externalPrincipalId"),
                Objects.requireNonNull(role, "role")));
        return membershipId;
    }

    @Transactional(readOnly = true)
    @PreAuthorize("@tenantAuthorization.hasRole(#tenantId, T(com.portfolio.booking.tenant.TenantRole).ADMIN)")
    public Optional<Membership> findMembership(UUID tenantId, UUID membershipId) {
        Objects.requireNonNull(tenantId, "tenantId");
        Objects.requireNonNull(membershipId, "membershipId");
        return memberships.findOwnedBy(tenantId, membershipId).map(Membership::from);
    }

    @Transactional(readOnly = true)
    public Optional<TenantRole> findCurrentPrincipalRole(UUID tenantId) {
        return memberships.findRole(
                Objects.requireNonNull(tenantId, "tenantId"),
                AuthenticatedPrincipal.currentId());
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        return value;
    }

    public record Membership(
            UUID id,
            UUID tenantId,
            String externalPrincipalId,
            TenantRole role) {

        private static Membership from(TenantMembership membership) {
            return new Membership(
                    membership.id(),
                    membership.tenantId(),
                    membership.externalPrincipalId(),
                    membership.role());
        }
    }
}
