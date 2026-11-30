package com.portfolio.booking.catalog;

import org.springframework.data.repository.Repository;

interface ServiceResourceEligibilityRepository
        extends Repository<ServiceResourceEligibility, ServiceResourceEligibility.EligibilityId> {

    ServiceResourceEligibility save(ServiceResourceEligibility eligibility);
}
