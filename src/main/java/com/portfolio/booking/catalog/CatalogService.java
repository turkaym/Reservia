package com.portfolio.booking.catalog;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;

public class CatalogService {

    private final ServiceOfferingRepository services;
    private final BookableResourceRepository resources;
    private final ServiceResourceEligibilityRepository eligibility;

    CatalogService(
            ServiceOfferingRepository services,
            BookableResourceRepository resources,
            ServiceResourceEligibilityRepository eligibility) {
        this.services = services;
        this.resources = resources;
        this.eligibility = eligibility;
    }

    @Transactional
    @PreAuthorize("@tenantAuthorization.hasRole(#tenantId, T(com.portfolio.booking.tenant.TenantRole).ADMIN)")
    public UUID createServiceOffering(UUID tenantId, String name) {
        UUID serviceId = UUID.randomUUID();
        services.save(new ServiceOffering(
                serviceId,
                Objects.requireNonNull(tenantId, "tenantId"),
                requireText(name, "name")));
        return serviceId;
    }

    @Transactional
    @PreAuthorize("@tenantAuthorization.hasRole(#tenantId, T(com.portfolio.booking.tenant.TenantRole).ADMIN)")
    public UUID createBookableResource(UUID tenantId, String name) {
        UUID resourceId = UUID.randomUUID();
        resources.save(new BookableResource(
                resourceId,
                Objects.requireNonNull(tenantId, "tenantId"),
                requireText(name, "name")));
        return resourceId;
    }

    @Transactional(readOnly = true)
    @PreAuthorize("@tenantAuthorization.hasRole(#tenantId, T(com.portfolio.booking.tenant.TenantRole).MEMBER)")
    public Optional<ServiceOfferingView> findServiceOffering(UUID tenantId, UUID serviceId) {
        return services.findOwnedBy(
                        Objects.requireNonNull(tenantId, "tenantId"),
                        Objects.requireNonNull(serviceId, "serviceId"))
                .map(ServiceOfferingView::from);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("@tenantAuthorization.hasRole(#tenantId, T(com.portfolio.booking.tenant.TenantRole).MEMBER)")
    public Optional<BookableResourceView> findBookableResource(UUID tenantId, UUID resourceId) {
        return resources.findOwnedBy(
                        Objects.requireNonNull(tenantId, "tenantId"),
                        Objects.requireNonNull(resourceId, "resourceId"))
                .map(BookableResourceView::from);
    }

    @Transactional
    @PreAuthorize("@tenantAuthorization.hasRole(#tenantId, T(com.portfolio.booking.tenant.TenantRole).ADMIN)")
    public void addEligibleResource(UUID tenantId, UUID serviceId, UUID resourceId) {
        Objects.requireNonNull(tenantId, "tenantId");
        Objects.requireNonNull(serviceId, "serviceId");
        Objects.requireNonNull(resourceId, "resourceId");
        services.findOwnedBy(tenantId, serviceId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Service offering not found for tenant: " + serviceId));
        resources.findOwnedBy(tenantId, resourceId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Bookable resource not found for tenant: " + resourceId));
        eligibility.save(new ServiceResourceEligibility(tenantId, serviceId, resourceId));
    }

    @Transactional(readOnly = true)
    @PreAuthorize("@tenantAuthorization.hasRole(#tenantId, T(com.portfolio.booking.tenant.TenantRole).MEMBER)")
    public List<BookableResourceView> findEligibleResources(UUID tenantId, UUID serviceId) {
        Objects.requireNonNull(tenantId, "tenantId");
        Objects.requireNonNull(serviceId, "serviceId");
        return resources.findEligibleFor(tenantId, serviceId).stream()
                .map(BookableResourceView::from)
                .toList();
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        return value;
    }

    public record ServiceOfferingView(UUID id, UUID tenantId, String name) {

        private static ServiceOfferingView from(ServiceOffering service) {
            return new ServiceOfferingView(service.id(), service.tenantId(), service.name());
        }
    }

    public record BookableResourceView(UUID id, UUID tenantId, String name) {

        private static BookableResourceView from(BookableResource resource) {
            return new BookableResourceView(resource.id(), resource.tenantId(), resource.name());
        }
    }
}
