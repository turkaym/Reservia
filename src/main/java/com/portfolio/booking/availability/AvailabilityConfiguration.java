package com.portfolio.booking.availability;

import com.portfolio.booking.catalog.CatalogService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class AvailabilityConfiguration {

    @Bean
    AvailabilityService availabilityService(
            ObjectProvider<CatalogService> catalog,
            ObjectProvider<AvailabilityScheduleRepository> schedules,
            ObjectProvider<WeeklyAvailabilityWindowRepository> weeklyWindows,
            ObjectProvider<AvailabilityDateExceptionRepository> exceptions,
            ObjectProvider<ExceptionAvailabilityWindowRepository> exceptionWindows) {
        CatalogService catalogService = catalog.getIfAvailable();
        AvailabilityScheduleRepository scheduleRepository = schedules.getIfAvailable();
        WeeklyAvailabilityWindowRepository weeklyRepository = weeklyWindows.getIfAvailable();
        AvailabilityDateExceptionRepository exceptionRepository = exceptions.getIfAvailable();
        ExceptionAvailabilityWindowRepository windowRepository = exceptionWindows.getIfAvailable();
        return catalogService == null
                        || scheduleRepository == null
                        || weeklyRepository == null
                        || exceptionRepository == null
                        || windowRepository == null
                ? null
                : new AvailabilityService(
                        catalogService,
                        scheduleRepository,
                        weeklyRepository,
                        exceptionRepository,
                        windowRepository);
    }
}
