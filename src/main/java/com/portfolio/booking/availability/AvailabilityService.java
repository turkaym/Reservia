package com.portfolio.booking.availability;

import com.portfolio.booking.catalog.CatalogService;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;

public class AvailabilityService {

    private final CatalogService catalog;
    private final AvailabilityScheduleRepository schedules;
    private final WeeklyAvailabilityWindowRepository weeklyWindows;
    private final AvailabilityDateExceptionRepository exceptions;
    private final ExceptionAvailabilityWindowRepository exceptionWindows;

    AvailabilityService(
            CatalogService catalog,
            AvailabilityScheduleRepository schedules,
            WeeklyAvailabilityWindowRepository weeklyWindows,
            AvailabilityDateExceptionRepository exceptions,
            ExceptionAvailabilityWindowRepository exceptionWindows) {
        this.catalog = catalog;
        this.schedules = schedules;
        this.weeklyWindows = weeklyWindows;
        this.exceptions = exceptions;
        this.exceptionWindows = exceptionWindows;
    }

    @Transactional
    @PreAuthorize("@tenantAuthorization.hasRole(#tenantId, T(com.portfolio.booking.tenant.TenantRole).ADMIN)")
    public void configureSchedule(
            UUID tenantId, UUID resourceId, ZoneId zoneId, List<WeeklyWindow> windows) {
        requireOwnedResource(tenantId, resourceId);
        Objects.requireNonNull(zoneId, "zoneId");
        if (!ZoneId.getAvailableZoneIds().contains(zoneId.getId())) {
            throw new IllegalArgumentException("zoneId must be an IANA time-zone identifier");
        }
        List<WeeklyWindow> validated = AvailabilityCalculator.validateWeekly(windows);
        AvailabilitySchedule schedule = schedules.findByTenantIdAndResourceId(tenantId, resourceId)
                .map(existing -> existing.changeZone(zoneId))
                .orElseGet(() -> new AvailabilitySchedule(
                        UUID.randomUUID(), tenantId, resourceId, zoneId));
        schedules.save(schedule);
        weeklyWindows.deleteByTenantIdAndResourceId(tenantId, resourceId);
        weeklyWindows.flush();
        weeklyWindows.saveAll(validated.stream()
                .map(window -> new WeeklyAvailabilityWindow(
                        UUID.randomUUID(), tenantId, resourceId, window))
                .toList());
    }

    @Transactional
    @PreAuthorize("@tenantAuthorization.hasRole(#tenantId, T(com.portfolio.booking.tenant.TenantRole).ADMIN)")
    public void replaceDateException(UUID tenantId, UUID resourceId, DateException exception) {
        requireOwnedResource(tenantId, resourceId);
        Objects.requireNonNull(exception, "exception");
        AvailabilityCalculator.validateLocal(exception.windows());
        schedules.findByTenantIdAndResourceId(tenantId, resourceId)
                .orElseThrow(() -> notFound(resourceId));

        exceptions.findByTenantIdAndResourceIdAndExceptionDate(
                        tenantId, resourceId, exception.date())
                .ifPresent(existing -> {
                    exceptionWindows.deleteByExceptionId(existing.id());
                    exceptions.delete(existing);
                    exceptions.flush();
                });
        AvailabilityDateException saved = exceptions.save(new AvailabilityDateException(
                UUID.randomUUID(), tenantId, resourceId, exception.date()));
        exceptionWindows.saveAll(exception.windows().stream()
                .map(window -> new ExceptionAvailabilityWindow(
                        UUID.randomUUID(), saved.id(), window))
                .toList());
    }

    @Transactional(readOnly = true)
    @PreAuthorize("@tenantAuthorization.hasRole(#tenantId, T(com.portfolio.booking.tenant.TenantRole).MEMBER)")
    public List<Interval> findAvailability(
            UUID tenantId, UUID resourceId, Instant rangeStart, Instant rangeEnd) {
        Objects.requireNonNull(tenantId, "tenantId");
        Objects.requireNonNull(resourceId, "resourceId");
        Objects.requireNonNull(rangeStart, "rangeStart");
        Objects.requireNonNull(rangeEnd, "rangeEnd");
        if (!rangeStart.isBefore(rangeEnd)) {
            throw new IllegalArgumentException("range start must be before end");
        }
        if (catalog.findBookableResource(tenantId, resourceId).isEmpty()) {
            return List.of();
        }
        return schedules.findByTenantIdAndResourceId(tenantId, resourceId)
                .map(schedule -> AvailabilityCalculator.schedule(
                                schedule.zoneId(),
                                weeklyWindows.findByTenantIdAndResourceIdOrderByDayOfWeekAscStartTimeAsc(
                                                tenantId, resourceId)
                                        .stream()
                                        .map(WeeklyAvailabilityWindow::toValue)
                                        .toList(),
                                exceptions.findByTenantIdAndResourceIdOrderByExceptionDateAsc(
                                                tenantId, resourceId)
                                        .stream()
                                        .map(item -> new DateException(
                                                item.exceptionDate(),
                                                exceptionWindows
                                                        .findByExceptionIdOrderByStartTimeAsc(item.id())
                                                        .stream()
                                                        .map(ExceptionAvailabilityWindow::toValue)
                                                        .toList()))
                                        .toList())
                        .intervals(rangeStart, rangeEnd))
                .orElseGet(List::of);
    }

    private void requireOwnedResource(UUID tenantId, UUID resourceId) {
        Objects.requireNonNull(tenantId, "tenantId");
        Objects.requireNonNull(resourceId, "resourceId");
        catalog.findBookableResource(tenantId, resourceId)
                .orElseThrow(() -> notFound(resourceId));
    }

    private static IllegalArgumentException notFound(UUID resourceId) {
        return new IllegalArgumentException("Bookable resource not found for tenant: " + resourceId);
    }

    public record WeeklyWindow(DayOfWeek dayOfWeek, LocalTime startTime, LocalTime endTime) {
        public WeeklyWindow {
            Objects.requireNonNull(dayOfWeek, "dayOfWeek");
            validateWindow(startTime, endTime);
        }
    }

    public record LocalWindow(LocalTime startTime, LocalTime endTime) {
        public LocalWindow {
            validateWindow(startTime, endTime);
        }
    }

    public record DateException(LocalDate date, List<LocalWindow> windows) {
        public DateException {
            Objects.requireNonNull(date, "date");
            windows = List.copyOf(Objects.requireNonNull(windows, "windows"));
        }
    }

    public record Interval(Instant start, Instant end) {
        public Interval {
            Objects.requireNonNull(start, "start");
            Objects.requireNonNull(end, "end");
            if (!start.isBefore(end)) {
                throw new IllegalArgumentException("interval start must be before end");
            }
        }
    }

    private static void validateWindow(LocalTime startTime, LocalTime endTime) {
        Objects.requireNonNull(startTime, "startTime");
        Objects.requireNonNull(endTime, "endTime");
        if (!startTime.isBefore(endTime)) {
            throw new IllegalArgumentException("window start must be before end");
        }
    }
}
