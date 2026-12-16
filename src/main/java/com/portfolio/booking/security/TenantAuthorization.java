package com.portfolio.booking.security;

import com.portfolio.booking.tenant.TenantMembershipService;
import com.portfolio.booking.tenant.TenantRole;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class TenantAuthorization {

    private final TenantMembershipService memberships;

    TenantAuthorization(TenantMembershipService memberships) {
        this.memberships = memberships;
    }

    public boolean hasRole(UUID tenantId, TenantRole requiredRole) {
        Objects.requireNonNull(tenantId, "tenantId");
        Objects.requireNonNull(requiredRole, "requiredRole");
        return memberships.findCurrentPrincipalRole(tenantId)
                .filter(role -> requiredRole == TenantRole.MEMBER || role == TenantRole.ADMIN)
                .isPresent();
    }
}
