package com.portfolio.booking.availability;

import com.portfolio.booking.availability.AvailabilityService.LocalWindow;
import com.portfolio.booking.availability.AvailabilityService.WeeklyWindow;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.repository.Repository;

@Entity
@Table(name = "availability_schedules")
class AvailabilitySchedule {
    @Id private UUID id;
    @Column(name = "tenant_id", nullable = false) private UUID tenantId;
    @Column(name = "resource_id", nullable = false) private UUID resourceId;
    @Column(name = "zone_id", nullable = false, length = 64) private String zoneId;

    protected AvailabilitySchedule() {
    }

    AvailabilitySchedule(UUID id, UUID tenantId, UUID resourceId, ZoneId zoneId) {
        this.id = id;
        this.tenantId = tenantId;
        this.resourceId = resourceId;
        this.zoneId = zoneId.getId();
    }

    AvailabilitySchedule changeZone(ZoneId zoneId) {
        this.zoneId = zoneId.getId();
        return this;
    }

    ZoneId zoneId() {
        return ZoneId.of(zoneId);
    }
}

@Entity
@Table(name = "weekly_availability_windows")
class WeeklyAvailabilityWindow {
    @Id private UUID id;
    @Column(name = "tenant_id", nullable = false) private UUID tenantId;
    @Column(name = "resource_id", nullable = false) private UUID resourceId;
    @Enumerated(EnumType.STRING)
    @Column(name = "day_of_week", nullable = false, length = 9)
    private DayOfWeek dayOfWeek;
    @Column(name = "start_time", nullable = false) private LocalTime startTime;
    @Column(name = "end_time", nullable = false) private LocalTime endTime;

    protected WeeklyAvailabilityWindow() {
    }

    WeeklyAvailabilityWindow(UUID id, UUID tenantId, UUID resourceId, WeeklyWindow window) {
        this.id = id;
        this.tenantId = tenantId;
        this.resourceId = resourceId;
        this.dayOfWeek = window.dayOfWeek();
        this.startTime = window.startTime();
        this.endTime = window.endTime();
    }

    WeeklyWindow toValue() {
        return new WeeklyWindow(dayOfWeek, startTime, endTime);
    }
}

@Entity
@Table(name = "availability_date_exceptions")
class AvailabilityDateException {
    @Id private UUID id;
    @Column(name = "tenant_id", nullable = false) private UUID tenantId;
    @Column(name = "resource_id", nullable = false) private UUID resourceId;
    @Column(name = "exception_date", nullable = false) private LocalDate exceptionDate;

    protected AvailabilityDateException() {
    }

    AvailabilityDateException(UUID id, UUID tenantId, UUID resourceId, LocalDate exceptionDate) {
        this.id = id;
        this.tenantId = tenantId;
        this.resourceId = resourceId;
        this.exceptionDate = exceptionDate;
    }

    UUID id() {
        return id;
    }

    LocalDate exceptionDate() {
        return exceptionDate;
    }
}

@Entity
@Table(name = "exception_availability_windows")
class ExceptionAvailabilityWindow {
    @Id private UUID id;
    @Column(name = "exception_id", nullable = false) private UUID exceptionId;
    @Column(name = "start_time", nullable = false) private LocalTime startTime;
    @Column(name = "end_time", nullable = false) private LocalTime endTime;

    protected ExceptionAvailabilityWindow() {
    }

    ExceptionAvailabilityWindow(UUID id, UUID exceptionId, LocalWindow window) {
        this.id = id;
        this.exceptionId = exceptionId;
        this.startTime = window.startTime();
        this.endTime = window.endTime();
    }

    LocalWindow toValue() {
        return new LocalWindow(startTime, endTime);
    }
}

interface AvailabilityScheduleRepository extends Repository<AvailabilitySchedule, UUID> {
    AvailabilitySchedule save(AvailabilitySchedule schedule);
    Optional<AvailabilitySchedule> findByTenantIdAndResourceId(UUID tenantId, UUID resourceId);
}

interface WeeklyAvailabilityWindowRepository extends Repository<WeeklyAvailabilityWindow, UUID> {
    List<WeeklyAvailabilityWindow> saveAll(Iterable<WeeklyAvailabilityWindow> windows);
    void deleteByTenantIdAndResourceId(UUID tenantId, UUID resourceId);
    void flush();
    List<WeeklyAvailabilityWindow> findByTenantIdAndResourceIdOrderByDayOfWeekAscStartTimeAsc(
            UUID tenantId, UUID resourceId);
}

interface AvailabilityDateExceptionRepository extends Repository<AvailabilityDateException, UUID> {
    AvailabilityDateException save(AvailabilityDateException exception);
    void delete(AvailabilityDateException exception);
    void flush();
    Optional<AvailabilityDateException> findByTenantIdAndResourceIdAndExceptionDate(
            UUID tenantId, UUID resourceId, LocalDate date);
    List<AvailabilityDateException> findByTenantIdAndResourceIdOrderByExceptionDateAsc(
            UUID tenantId, UUID resourceId);
}

interface ExceptionAvailabilityWindowRepository extends Repository<ExceptionAvailabilityWindow, UUID> {
    List<ExceptionAvailabilityWindow> saveAll(Iterable<ExceptionAvailabilityWindow> windows);
    void deleteByExceptionId(UUID exceptionId);
    List<ExceptionAvailabilityWindow> findByExceptionIdOrderByStartTimeAsc(UUID exceptionId);
}
