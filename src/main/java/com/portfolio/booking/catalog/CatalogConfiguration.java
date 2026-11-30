package com.portfolio.booking.catalog;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class CatalogConfiguration {

    @Bean
    CatalogService catalogService(
            ObjectProvider<ServiceOfferingRepository> services,
            ObjectProvider<BookableResourceRepository> resources,
            ObjectProvider<ServiceResourceEligibilityRepository> eligibility) {
        ServiceOfferingRepository serviceRepository = services.getIfAvailable();
        BookableResourceRepository resourceRepository = resources.getIfAvailable();
        ServiceResourceEligibilityRepository eligibilityRepository = eligibility.getIfAvailable();
        return serviceRepository == null || resourceRepository == null || eligibilityRepository == null
                ? null
                : new CatalogService(serviceRepository, resourceRepository, eligibilityRepository);
    }
}
