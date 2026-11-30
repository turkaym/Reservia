CREATE TABLE service_offerings (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL REFERENCES tenants (id) ON DELETE CASCADE,
    name VARCHAR(200) NOT NULL CHECK (BTRIM(name) <> ''),
    CONSTRAINT uq_service_offerings_tenant_id_id UNIQUE (tenant_id, id),
    CONSTRAINT uq_service_offerings_tenant_id_name UNIQUE (tenant_id, name)
);

CREATE TABLE bookable_resources (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL REFERENCES tenants (id) ON DELETE CASCADE,
    name VARCHAR(200) NOT NULL CHECK (BTRIM(name) <> ''),
    CONSTRAINT uq_bookable_resources_tenant_id_id UNIQUE (tenant_id, id),
    CONSTRAINT uq_bookable_resources_tenant_id_name UNIQUE (tenant_id, name)
);

CREATE TABLE service_resource_eligibility (
    tenant_id UUID NOT NULL,
    service_id UUID NOT NULL,
    resource_id UUID NOT NULL,
    PRIMARY KEY (tenant_id, service_id, resource_id),
    CONSTRAINT fk_eligibility_service
        FOREIGN KEY (tenant_id, service_id)
        REFERENCES service_offerings (tenant_id, id)
        ON DELETE CASCADE,
    CONSTRAINT fk_eligibility_resource
        FOREIGN KEY (tenant_id, resource_id)
        REFERENCES bookable_resources (tenant_id, id)
        ON DELETE CASCADE
);

CREATE INDEX idx_service_resource_eligibility_tenant_resource
    ON service_resource_eligibility (tenant_id, resource_id);
