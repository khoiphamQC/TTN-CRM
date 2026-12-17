-- V8: Phase 2 Commercial Core (Resource Estimations, Quotations, Contracts & Milestones)

CREATE TABLE resource_estimations (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id      UUID           NOT NULL REFERENCES tenants (id),
    opportunity_id UUID           NOT NULL REFERENCES opportunities (id),
    title          VARCHAR(255)   NOT NULL,
    currency       VARCHAR(3)     NOT NULL DEFAULT 'USD',
    total_man_days DECIMAL(12, 2) NOT NULL DEFAULT 0,
    total_cost     DECIMAL(15, 2) NOT NULL DEFAULT 0,
    notes          TEXT,
    created_by     UUID           NOT NULL REFERENCES users (id),
    created_at     TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at     TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_resource_estimations_tenant_opp ON resource_estimations (tenant_id, opportunity_id);

CREATE TABLE estimation_items (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id     UUID           NOT NULL REFERENCES tenants (id),
    estimation_id UUID           NOT NULL REFERENCES resource_estimations (id) ON DELETE CASCADE,
    role_name     VARCHAR(100)   NOT NULL,
    seniority     VARCHAR(32)    NOT NULL DEFAULT 'SENIOR',
    man_days      DECIMAL(10, 2) NOT NULL CHECK (man_days > 0),
    unit_rate     DECIMAL(15, 2) NOT NULL CHECK (unit_rate >= 0),
    line_total    DECIMAL(15, 2) NOT NULL CHECK (line_total >= 0),
    position      INT            NOT NULL DEFAULT 0
);

CREATE INDEX idx_estimation_items_tenant_est ON estimation_items (tenant_id, estimation_id, position);

CREATE TABLE quotations (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id      UUID           NOT NULL REFERENCES tenants (id),
    opportunity_id UUID           NOT NULL REFERENCES opportunities (id),
    estimation_id  UUID REFERENCES resource_estimations (id),
    version_number INT            NOT NULL,
    title          VARCHAR(255)   NOT NULL,
    status         VARCHAR(32)    NOT NULL DEFAULT 'DRAFT',
    currency       VARCHAR(3)     NOT NULL DEFAULT 'USD',
    subtotal       DECIMAL(15, 2) NOT NULL DEFAULT 0,
    discount_pct   DECIMAL(5, 2)  NOT NULL DEFAULT 0 CHECK (discount_pct >= 0 AND discount_pct <= 100),
    total_amount   DECIMAL(15, 2) NOT NULL DEFAULT 0,
    valid_until    DATE,
    notes          TEXT,
    created_by     UUID           NOT NULL REFERENCES users (id),
    approved_by    UUID REFERENCES users (id),
    approved_at    TIMESTAMPTZ,
    created_at     TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at     TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_quotations_tenant_opp_version UNIQUE (tenant_id, opportunity_id, version_number)
);

CREATE INDEX idx_quotations_tenant_opp ON quotations (tenant_id, opportunity_id, version_number DESC);

CREATE TABLE quotation_items (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id    UUID           NOT NULL REFERENCES tenants (id),
    quotation_id UUID           NOT NULL REFERENCES quotations (id) ON DELETE CASCADE,
    description  VARCHAR(500)   NOT NULL,
    quantity     DECIMAL(10, 2) NOT NULL CHECK (quantity > 0),
    unit_price   DECIMAL(15, 2) NOT NULL CHECK (unit_price >= 0),
    line_total   DECIMAL(15, 2) NOT NULL CHECK (line_total >= 0),
    position     INT            NOT NULL DEFAULT 0
);

CREATE INDEX idx_quotation_items_tenant_quote ON quotation_items (tenant_id, quotation_id, position);

CREATE TABLE contracts (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id       UUID           NOT NULL REFERENCES tenants (id),
    opportunity_id  UUID           NOT NULL REFERENCES opportunities (id),
    quotation_id    UUID REFERENCES quotations (id),
    contract_number VARCHAR(64)    NOT NULL,
    title           VARCHAR(255)   NOT NULL,
    status          VARCHAR(32)    NOT NULL DEFAULT 'DRAFT',
    currency        VARCHAR(3)     NOT NULL DEFAULT 'USD',
    contract_value  DECIMAL(15, 2) NOT NULL CHECK (contract_value >= 0),
    signed_at       DATE,
    start_date      DATE,
    end_date        DATE,
    created_by      UUID           NOT NULL REFERENCES users (id),
    created_at      TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_contracts_tenant_number UNIQUE (tenant_id, contract_number),
    CONSTRAINT uq_contracts_tenant_opp UNIQUE (tenant_id, opportunity_id)
);

CREATE TABLE contract_milestones (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id   UUID           NOT NULL REFERENCES tenants (id),
    contract_id UUID           NOT NULL REFERENCES contracts (id) ON DELETE CASCADE,
    title       VARCHAR(255)   NOT NULL,
    amount      DECIMAL(15, 2) NOT NULL CHECK (amount >= 0),
    due_date    DATE,
    status      VARCHAR(32)    NOT NULL DEFAULT 'PLANNED',
    paid_at     TIMESTAMPTZ,
    position    INT            NOT NULL DEFAULT 0
);

CREATE INDEX idx_contract_milestones_tenant_contract ON contract_milestones (tenant_id, contract_id, position);

-- Enable and FORCE Fail-Closed PostgreSQL Row-Level Security on all new Phase 2 tables
DO $$
DECLARE
    tbl TEXT;
    phase2_tables TEXT[] := ARRAY[
        'resource_estimations',
        'estimation_items',
        'quotations',
        'quotation_items',
        'contracts',
        'contract_milestones'
    ];
BEGIN
    FOREACH tbl IN ARRAY phase2_tables LOOP
        EXECUTE format('ALTER TABLE %I ENABLE ROW LEVEL SECURITY', tbl);
        EXECUTE format('ALTER TABLE %I FORCE ROW LEVEL SECURITY', tbl);
        EXECUTE format(
            'CREATE POLICY tenant_isolation_policy ON %I ' ||
            'USING (tenant_id = NULLIF(current_setting(''app.current_tenant_id'', true), '''')::uuid) ' ||
            'WITH CHECK (tenant_id = NULLIF(current_setting(''app.current_tenant_id'', true), '''')::uuid)',
            tbl
        );
    END LOOP;
END
$$;
