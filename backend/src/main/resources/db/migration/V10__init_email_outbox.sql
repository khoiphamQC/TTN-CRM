-- Phase 2: Email Worker (Outbox Pattern + RabbitMQ + SMTP) with PostgreSQL RLS

CREATE TABLE email_outbox (
    id              UUID PRIMARY KEY,
    tenant_id       UUID         NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    event_type      VARCHAR(50)  NOT NULL,
    dedup_key       VARCHAR(160) NOT NULL,
    recipient_email VARCHAR(255) NOT NULL,
    subject         VARCHAR(255) NOT NULL,
    body_html       TEXT         NOT NULL,
    status          VARCHAR(20)  NOT NULL DEFAULT 'PENDING',
    attempts        INT          NOT NULL DEFAULT 0,
    last_error      TEXT,
    next_retry_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    sent_at         TIMESTAMPTZ,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_email_outbox_tenant_dedup UNIQUE (tenant_id, dedup_key)
);

CREATE INDEX idx_email_outbox_tenant_status
    ON email_outbox (tenant_id, status, next_retry_at);

ALTER TABLE email_outbox ENABLE ROW LEVEL SECURITY;
ALTER TABLE email_outbox FORCE ROW LEVEL SECURITY;

CREATE POLICY tenant_isolation_policy ON email_outbox
    USING (tenant_id = NULLIF(current_setting('app.current_tenant_id', true), '')::uuid)
    WITH CHECK (tenant_id = NULLIF(current_setting('app.current_tenant_id', true), '')::uuid);

-- Controlled tenant enumeration for background workers; callers still bind RLS per tenantId
CREATE OR REPLACE FUNCTION list_tenant_ids_for_worker()
RETURNS TABLE (
    id   UUID,
    name VARCHAR(255)
)
LANGUAGE sql
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT t.id, t.name
    FROM tenants t
    WHERE t.status = 'ACTIVE'
    ORDER BY t.created_at ASC;
$$;

REVOKE ALL ON FUNCTION list_tenant_ids_for_worker() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION list_tenant_ids_for_worker() TO ttncrm_app;
