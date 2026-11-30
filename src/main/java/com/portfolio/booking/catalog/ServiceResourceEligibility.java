package com.portfolio.booking.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.util.UUID;

@Entity
@Table(name = "service_resource_eligibility")
class ServiceResourceEligibility {

    @EmbeddedId
    private EligibilityId id;

    protected ServiceResourceEligibility() {
    }

    ServiceResourceEligibility(UUID tenantId, UUID serviceId, UUID resourceId) {
        this.id = new EligibilityId(tenantId, serviceId, resourceId);
    }

    UUID tenantId() {
        return id.tenantId;
    }

    UUID serviceId() {
        return id.serviceId;
    }

    UUID resourceId() {
        return id.resourceId;
    }

    @Embeddable
    static class EligibilityId implements Serializable {

        @Column(name = "tenant_id", nullable = false)
        private UUID tenantId;

        @Column(name = "service_id", nullable = false)
        private UUID serviceId;

        @Column(name = "resource_id", nullable = false)
        private UUID resourceId;

        protected EligibilityId() {
        }

        EligibilityId(UUID tenantId, UUID serviceId, UUID resourceId) {
            this.tenantId = tenantId;
            this.serviceId = serviceId;
            this.resourceId = resourceId;
        }

        @Override
        public boolean equals(Object other) {
            return this == other || other instanceof EligibilityId that
                    && tenantId.equals(that.tenantId)
                    && serviceId.equals(that.serviceId)
                    && resourceId.equals(that.resourceId);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(tenantId, serviceId, resourceId);
        }
    }
}
