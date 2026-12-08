package com.portfolio.booking.booking;

import com.portfolio.booking.availability.AvailabilityService;
import com.portfolio.booking.catalog.CatalogService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class BookingConfiguration {

    @Bean
    BookingService bookingService(
            ObjectProvider<CatalogService> catalog,
            ObjectProvider<AvailabilityService> availability,
            ObjectProvider<BookingRepository> bookings) {
        CatalogService catalogService = catalog.getIfAvailable();
        AvailabilityService availabilityService = availability.getIfAvailable();
        BookingRepository bookingRepository = bookings.getIfAvailable();
        return catalogService == null || availabilityService == null || bookingRepository == null
                ? null
                : new BookingService(catalogService, availabilityService, bookingRepository);
    }
}
