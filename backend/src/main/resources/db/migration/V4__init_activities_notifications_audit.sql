-- V4: Activities, Tasks, In-App Notifications, and Immutable Audit Logs

CREATE TABLE activities (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id     UUID         NOT NULL REFERENCES tenants (id),
    entity_type   VARCHAR(32)  NOT NULL,
    entity_id     UUID         NOT NULL,
    activity_type VARCHAR(32)  NOT NULL,
    subject       VARCHAR(255) NOT NULL,
    description   TEXT,
    occurred_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    created_by    UUID         NOT NULL REFERENCES users (id),
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_activities_tenant_entity ON activities (tenant_id, entity_type, entity_id, occurred_at DESC);

CREATE TABLE tasks (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id    UUID         NOT NULL REFERENCES tenants (id),
    entity_type  VARCHAR(32),
    entity_id    UUID,
    title        VARCHAR(255) NOT NULL,
    description  TEXT,
    due_at       TIMESTAMPTZ,
    priority     VARCHAR(16)  NOT NULL DEFAULT 'MEDIUM',
    status       VARCHAR(32)  NOT NULL DEFAULT 'TODO',
    assignee_id  UUID         NOT NULL REFERENCES users (id),
    created_by   UUID         NOT NULL REFERENCES users (id),
    completed_at TIMESTAMPTZ,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_tasks_tenant_assignee ON tasks (tenant_id, assignee_id, status, due_at);

CREATE TABLE notifications (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id      UUID         NOT NULL REFERENCES tenants (id),
    recipient_id   UUID         NOT NULL REFERENCES users (id),
    type           VARCHAR(64)  NOT NULL,
    title          VARCHAR(255) NOT NULL,
    message        TEXT,
    reference_type VARCHAR(32),
    reference_id   UUID,
    is_read        BOOLEAN      NOT NULL DEFAULT FALSE,
    read_at        TIMESTAMPTZ,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_notifications_tenant_recipient ON notifications (tenant_id, recipient_id, is_read, created_at DESC);

CREATE TABLE audit_logs (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id   UUID        NOT NULL REFERENCES tenants (id),
    actor_id    UUID REFERENCES users (id),
    action      VARCHAR(64) NOT NULL,
    entity_type VARCHAR(32) NOT NULL,
    entity_id   UUID        NOT NULL,
    metadata    JSONB,
    ip_address  VARCHAR(64),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_audit_logs_tenant_entity ON audit_logs (tenant_id, entity_type, entity_id, created_at DESC);
