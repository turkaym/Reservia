package com.portfolio.booking.catalog;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

interface BookableResourceRepository extends Repository<BookableResource, UUID> {

    BookableResource save(BookableResource resource);

    @Query("""
            select resource
            from BookableResource resource
            where resource.tenantId = :tenantId and resource.id = :resourceId
            """)
    Optional<BookableResource> findOwnedBy(
            @Param("tenantId") UUID tenantId,
            @Param("resourceId") UUID resourceId);

    @Query("""
            select resource
            from BookableResource resource, ServiceResourceEligibility eligibility
            where eligibility.id.tenantId = :tenantId
              and eligibility.id.serviceId = :serviceId
              and resource.tenantId = eligibility.id.tenantId
              and resource.id = eligibility.id.resourceId
            """)
    List<BookableResource> findEligibleFor(
            @Param("tenantId") UUID tenantId,
            @Param("serviceId") UUID serviceId);
}
