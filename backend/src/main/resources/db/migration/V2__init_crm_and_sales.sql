-- V2: CRM (Accounts, Contacts, Leads) and Sales (Pipeline Stages, Opportunities)

CREATE TABLE accounts (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id    UUID         NOT NULL REFERENCES tenants (id),
    name         VARCHAR(255) NOT NULL,
    industry     VARCHAR(128),
    website      VARCHAR(255),
    country      VARCHAR(100),
    company_size VARCHAR(64),
    owner_id     UUID REFERENCES users (id),
    notes        TEXT,
    deleted_at   TIMESTAMPTZ,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX uq_accounts_tenant_name_active
    ON accounts (tenant_id, name)
    WHERE deleted_at IS NULL;

CREATE TABLE contacts (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id  UUID         NOT NULL REFERENCES tenants (id),
    account_id UUID         NOT NULL REFERENCES accounts (id),
    full_name  VARCHAR(255) NOT NULL,
    email      VARCHAR(255),
    phone      VARCHAR(64),
    job_title  VARCHAR(128),
    is_primary BOOLEAN      NOT NULL DEFAULT FALSE,
    deleted_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_contacts_tenant_account ON contacts (tenant_id, account_id);

CREATE TABLE pipeline_stages (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id      UUID         NOT NULL REFERENCES tenants (id),
    name           VARCHAR(128) NOT NULL,
    code           VARCHAR(64)  NOT NULL,
    position       INT          NOT NULL,
    probability    INT          NOT NULL CHECK (probability BETWEEN 0 AND 100),
    is_closed_won  BOOLEAN      NOT NULL DEFAULT FALSE,
    is_closed_lost BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_pipeline_stages_tenant_code UNIQUE (tenant_id, code),
    CONSTRAINT uq_pipeline_stages_tenant_pos UNIQUE (tenant_id, position)
);

CREATE TABLE opportunities (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id           UUID           NOT NULL REFERENCES tenants (id),
    account_id          UUID           NOT NULL REFERENCES accounts (id),
    primary_contact_id  UUID REFERENCES contacts (id),
    stage_id            UUID           NOT NULL REFERENCES pipeline_stages (id),
    title               VARCHAR(255)   NOT NULL,
    estimated_value     DECIMAL(15, 2) CHECK (estimated_value IS NULL OR estimated_value >= 0),
    currency            VARCHAR(3)     NOT NULL DEFAULT 'USD',
    expected_close_date DATE,
    owner_id            UUID           NOT NULL REFERENCES users (id),
    presales_id         UUID REFERENCES users (id),
    lost_reason         TEXT,
    closed_at           TIMESTAMPTZ,
    deleted_at          TIMESTAMPTZ,
    created_at          TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_opportunities_tenant_stage ON opportunities (tenant_id, stage_id);
CREATE INDEX idx_opportunities_tenant_owner ON opportunities (tenant_id, owner_id);
CREATE INDEX idx_opportunities_tenant_presales ON opportunities (tenant_id, presales_id);

CREATE TABLE leads (
    id                       UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id                UUID         NOT NULL REFERENCES tenants (id),
    full_name                VARCHAR(255) NOT NULL,
    company_name             VARCHAR(255),
    email                    VARCHAR(255),
    phone                    VARCHAR(64),
    source                   VARCHAR(64),
    status                   VARCHAR(32)  NOT NULL DEFAULT 'NEW',
    owner_id                 UUID REFERENCES users (id),
    converted_account_id     UUID REFERENCES accounts (id),
    converted_contact_id     UUID REFERENCES contacts (id),
    converted_opportunity_id UUID REFERENCES opportunities (id),
    converted_at             TIMESTAMPTZ,
    created_by               UUID         NOT NULL REFERENCES users (id),
    created_at               TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at               TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_leads_tenant_status ON leads (tenant_id, status);
CREATE INDEX idx_leads_tenant_owner ON leads (tenant_id, owner_id);
