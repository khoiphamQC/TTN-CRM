-- V5: Enable and FORCE Fail-Closed PostgreSQL Row-Level Security on all tenant-scoped tables

DO $$
DECLARE
    tbl TEXT;
    tenant_tables TEXT[] := ARRAY[
        'tenant_memberships',
        'tenant_invitations',
        'leads',
        'accounts',
        'contacts',
        'pipeline_stages',
        'opportunities',
        'requirement_briefs',
        'delivery_handovers',
        'handover_checklist_items',
        'activities',
        'tasks',
        'notifications',
        'audit_logs'
    ];
BEGIN
    FOREACH tbl IN ARRAY tenant_tables LOOP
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
