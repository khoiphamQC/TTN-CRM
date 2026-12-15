-- V3: IT Outsourcing Core (Requirement Briefs, Delivery Handovers, Checklist Items)

CREATE TABLE requirement_briefs (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id           UUID        NOT NULL REFERENCES tenants (id),
    opportunity_id      UUID        NOT NULL REFERENCES opportunities (id),
    project_type        VARCHAR(32) NOT NULL,
    summary             TEXT,
    scope_description   TEXT,
    proposed_tech_stack TEXT,
    target_timeline     VARCHAR(255),
    budget_min          DECIMAL(15, 2) CHECK (budget_min IS NULL OR budget_min >= 0),
    budget_max          DECIMAL(15, 2) CHECK (budget_max IS NULL OR budget_max >= 0),
    currency            VARCHAR(3)  NOT NULL DEFAULT 'USD',
    presales_notes      TEXT,
    updated_by          UUID REFERENCES users (id),
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_requirement_briefs_tenant_opp UNIQUE (tenant_id, opportunity_id),
    CONSTRAINT chk_requirement_briefs_budget CHECK (
        budget_min IS NULL OR budget_max IS NULL OR budget_min <= budget_max
    )
);

CREATE TABLE delivery_handovers (
    id                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id            UUID        NOT NULL REFERENCES tenants (id),
    opportunity_id       UUID        NOT NULL REFERENCES opportunities (id),
    requirement_brief_id UUID REFERENCES requirement_briefs (id),
    delivery_manager_id  UUID REFERENCES users (id),
    handed_over_by       UUID        NOT NULL REFERENCES users (id),
    status               VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    project_summary      TEXT,
    key_commitments      TEXT,
    risks_and_notes      TEXT,
    accepted_at          TIMESTAMPTZ,
    created_at           TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at           TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_delivery_handovers_tenant_opp UNIQUE (tenant_id, opportunity_id)
);

CREATE INDEX idx_delivery_handovers_tenant_dm ON delivery_handovers (tenant_id, delivery_manager_id, status);

CREATE TABLE handover_checklist_items (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id    UUID         NOT NULL REFERENCES tenants (id),
    handover_id  UUID         NOT NULL REFERENCES delivery_handovers (id) ON DELETE CASCADE,
    title        VARCHAR(255) NOT NULL,
    is_completed BOOLEAN      NOT NULL DEFAULT FALSE,
    completed_by UUID REFERENCES users (id),
    completed_at TIMESTAMPTZ,
    position     INT          NOT NULL
);

CREATE INDEX idx_handover_checklist_tenant_handover ON handover_checklist_items (tenant_id, handover_id, position);
