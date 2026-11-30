package com.portfolio.booking.tenant;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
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
        tenants.save(new Tenant(tenantId, requireText(displayName, "displayName")));
        return tenantId;
    }

    @Transactional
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
    public Optional<Membership> findMembership(UUID tenantId, UUID membershipId) {
        Objects.requireNonNull(tenantId, "tenantId");
        Objects.requireNonNull(membershipId, "membershipId");
        return memberships.findOwnedBy(tenantId, membershipId).map(Membership::from);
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
