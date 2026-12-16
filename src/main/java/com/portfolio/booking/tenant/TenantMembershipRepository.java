package com.portfolio.booking.tenant;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

interface TenantMembershipRepository extends Repository<TenantMembership, UUID> {

    TenantMembership save(TenantMembership membership);

    @Query("""
            select membership
            from TenantMembership membership
            where membership.tenant.id = :tenantId and membership.id = :membershipId
            """)
    Optional<TenantMembership> findOwnedBy(
            @Param("tenantId") UUID tenantId,
            @Param("membershipId") UUID membershipId);

    @Query("""
            select membership.role
            from TenantMembership membership
            where membership.tenant.id = :tenantId
              and membership.externalPrincipalId = :externalPrincipalId
            """)
    Optional<TenantRole> findRole(
            @Param("tenantId") UUID tenantId,
            @Param("externalPrincipalId") String externalPrincipalId);
}
