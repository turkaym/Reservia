CREATE TABLE tenants (
    id UUID PRIMARY KEY,
    display_name VARCHAR(200) NOT NULL CHECK (BTRIM(display_name) <> '')
);

CREATE TABLE tenant_memberships (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL REFERENCES tenants (id) ON DELETE CASCADE,
    external_principal_id VARCHAR(255) NOT NULL CHECK (BTRIM(external_principal_id) <> ''),
    role VARCHAR(32) NOT NULL CHECK (role IN ('ADMIN', 'MEMBER')),
    CONSTRAINT uq_tenant_memberships_principal UNIQUE (tenant_id, external_principal_id)
);

CREATE INDEX idx_tenant_memberships_tenant_id_id
    ON tenant_memberships (tenant_id, id);
