CREATE EXTENSION IF NOT EXISTS btree_gist;

CREATE TABLE bookings (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL,
    service_id UUID NOT NULL,
    resource_id UUID NOT NULL,
    start_at TIMESTAMPTZ NOT NULL,
    end_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_bookings_interval_order CHECK (start_at < end_at),
    CONSTRAINT fk_bookings_eligibility
        FOREIGN KEY (tenant_id, service_id, resource_id)
        REFERENCES service_resource_eligibility (tenant_id, service_id, resource_id),
    CONSTRAINT ex_bookings_resource_interval
        EXCLUDE USING GIST (
            tenant_id WITH =,
            resource_id WITH =,
            tstzrange(start_at, end_at, '[)') WITH &&
        )
);

CREATE INDEX idx_bookings_tenant_service_start
    ON bookings (tenant_id, service_id, start_at);
