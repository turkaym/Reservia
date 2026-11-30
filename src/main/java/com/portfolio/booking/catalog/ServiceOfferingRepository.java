package com.portfolio.booking.catalog;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

interface ServiceOfferingRepository extends Repository<ServiceOffering, UUID> {

    ServiceOffering save(ServiceOffering service);

    @Query("""
            select service
            from ServiceOffering service
            where service.tenantId = :tenantId and service.id = :serviceId
            """)
    Optional<ServiceOffering> findOwnedBy(
            @Param("tenantId") UUID tenantId,
            @Param("serviceId") UUID serviceId);
}
