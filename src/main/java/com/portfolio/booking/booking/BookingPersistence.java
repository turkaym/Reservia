package com.portfolio.booking.booking;

import com.portfolio.booking.booking.BookingService.BookingResult;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.repository.Repository;

@Entity
@Table(name = "bookings")
class BookingPersistence {

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "service_id", nullable = false)
    private UUID serviceId;

    @Column(name = "resource_id", nullable = false)
    private UUID resourceId;

    @Column(name = "start_at", nullable = false)
    private Instant startAt;

    @Column(name = "end_at", nullable = false)
    private Instant endAt;

    protected BookingPersistence() {
    }

    BookingPersistence(
            UUID id,
            UUID tenantId,
            UUID serviceId,
            UUID resourceId,
            Instant startAt,
            Instant endAt) {
        this.id = id;
        this.tenantId = tenantId;
        this.serviceId = serviceId;
        this.resourceId = resourceId;
        this.startAt = startAt;
        this.endAt = endAt;
    }

    BookingResult toResult() {
        return new BookingResult(id, tenantId, serviceId, resourceId, startAt, endAt);
    }
}

interface BookingRepository extends Repository<BookingPersistence, UUID> {

    BookingPersistence save(BookingPersistence booking);

    void flush();
}
