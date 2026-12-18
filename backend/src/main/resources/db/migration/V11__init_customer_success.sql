-- Phase 3 (Batch 1): Customer Success, Renewal & Upselling with PostgreSQL FORCE RLS

CREATE TABLE customer_health_profiles (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    contract_id UUID NOT NULL REFERENCES contracts(id) ON DELETE CASCADE,
    health_score INT NOT NULL DEFAULT 85 CHECK (health_score >= 0 AND health_score <= 100),
    health_status VARCHAR(24) NOT NULL DEFAULT 'HEALTHY',
    renewal_status VARCHAR(32) NOT NULL DEFAULT 'MONITORING',
    renewal_target_date DATE,
    last_checkin_at TIMESTAMPTZ,
    upsell_opportunity_id UUID REFERENCES opportunities(id) ON DELETE SET NULL,
    notes TEXT,
    updated_by UUID NOT NULL REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (tenant_id, contract_id)
);

CREATE INDEX idx_customer_health_tenant_status
    ON customer_health_profiles (tenant_id, health_status, renewal_status);

ALTER TABLE customer_health_profiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE customer_health_profiles FORCE ROW LEVEL SECURITY;

CREATE POLICY tenant_isolation_policy ON customer_health_profiles
    USING (tenant_id = NULLIF(current_setting('app.current_tenant_id', true), '')::uuid)
    WITH CHECK (tenant_id = NULLIF(current_setting('app.current_tenant_id', true), '')::uuid);
