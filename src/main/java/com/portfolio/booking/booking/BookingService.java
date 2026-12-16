package com.portfolio.booking.booking;

import com.portfolio.booking.availability.AvailabilityService;
import com.portfolio.booking.catalog.CatalogService;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;

public class BookingService {

    private static final String EXCLUSION_VIOLATION = "23P01";

    private final CatalogService catalog;
    private final AvailabilityService availability;
    private final BookingRepository bookings;

    BookingService(
            CatalogService catalog,
            AvailabilityService availability,
            BookingRepository bookings) {
        this.catalog = catalog;
        this.availability = availability;
        this.bookings = bookings;
    }

    @Transactional
    @PreAuthorize("@tenantAuthorization.hasRole(#tenantId, T(com.portfolio.booking.tenant.TenantRole).MEMBER)")
    public BookingResult createBooking(
            UUID tenantId,
            UUID serviceId,
            UUID resourceId,
            Instant startAt,
            Instant endAt) {
        Objects.requireNonNull(tenantId, "tenantId");
        Objects.requireNonNull(serviceId, "serviceId");
        Objects.requireNonNull(resourceId, "resourceId");
        Objects.requireNonNull(startAt, "startAt");
        Objects.requireNonNull(endAt, "endAt");
        if (!startAt.isBefore(endAt)) {
            throw new IllegalArgumentException("startAt must be before endAt");
        }

        boolean eligible = catalog.findEligibleResources(tenantId, serviceId).stream()
                .anyMatch(resource -> resource.id().equals(resourceId));
        if (!eligible) {
            throw new IllegalArgumentException("Service and resource are not eligible for tenant");
        }

        boolean available = availability.findAvailability(tenantId, resourceId, startAt, endAt).stream()
                .anyMatch(interval -> !interval.start().isAfter(startAt)
                        && !interval.end().isBefore(endAt));
        if (!available) {
            throw new IllegalArgumentException("Requested interval is not available");
        }

        BookingPersistence booking = new BookingPersistence(
                UUID.randomUUID(), tenantId, serviceId, resourceId, startAt, endAt);
        try {
            bookings.save(booking);
            bookings.flush();
        } catch (DataIntegrityViolationException exception) {
            if (hasSqlState(exception, EXCLUSION_VIOLATION)) {
                throw new BookingConflictException(
                        "Booking conflicts with an existing reservation", exception);
            }
            throw exception;
        }
        return booking.toResult();
    }

    private static boolean hasSqlState(Throwable exception, String sqlState) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sqlException
                    && sqlState.equals(sqlException.getSQLState())) {
                return true;
            }
        }
        return false;
    }

    public record BookingResult(
            UUID id,
            UUID tenantId,
            UUID serviceId,
            UUID resourceId,
            Instant startAt,
            Instant endAt) {}

    public static class BookingConflictException extends RuntimeException {

        public BookingConflictException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
