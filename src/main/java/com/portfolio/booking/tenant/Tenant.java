package com.portfolio.booking.tenant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "tenants")
class Tenant {

    @Id
    private UUID id;

    @Column(name = "display_name", nullable = false, length = 200)
    private String displayName;

    protected Tenant() {
    }

    Tenant(UUID id, String displayName) {
        this.id = id;
        this.displayName = displayName;
    }

    UUID id() {
        return id;
    }
}
