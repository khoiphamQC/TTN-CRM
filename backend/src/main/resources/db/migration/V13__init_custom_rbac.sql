-- Milestone W1-1: Custom RBAC Matrix per Tenant with PostgreSQL FORCE RLS

CREATE TABLE tenant_role_permissions (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    role VARCHAR(32) NOT NULL CHECK (role IN ('ORG_ADMIN', 'SALES_MANAGER', 'SALES_REP', 'PRESALES', 'DELIVERY')),
    permission_key VARCHAR(64) NOT NULL,
    allowed BOOLEAN NOT NULL DEFAULT TRUE,
    updated_by UUID NOT NULL REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (tenant_id, role, permission_key)
);

CREATE INDEX idx_tenant_role_permissions_tenant_role
    ON tenant_role_permissions (tenant_id, role);

ALTER TABLE tenant_role_permissions ENABLE ROW LEVEL SECURITY;
ALTER TABLE tenant_role_permissions FORCE ROW LEVEL SECURITY;

CREATE POLICY tenant_isolation_policy ON tenant_role_permissions
    USING (tenant_id = NULLIF(current_setting('app.current_tenant_id', true), '')::uuid)
    WITH CHECK (tenant_id = NULLIF(current_setting('app.current_tenant_id', true), '')::uuid);
