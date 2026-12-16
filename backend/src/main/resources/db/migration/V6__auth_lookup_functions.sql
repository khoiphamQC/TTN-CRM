-- V6: Controlled login membership lookup under FORCE ROW LEVEL SECURITY
-- Allows resolving active memberships strictly for the authenticating user_id
-- without granting BYPASSRLS or weakening tenant isolation.

CREATE POLICY tenant_memberships_login_lookup ON tenant_memberships
    FOR SELECT
    USING (
        user_id = NULLIF(current_setting('app.login_user_id', true), '')::uuid
    );

CREATE OR REPLACE FUNCTION resolve_user_login_memberships(p_user_id UUID)
RETURNS TABLE (
    tenant_id   UUID,
    tenant_name VARCHAR(255),
    tenant_slug VARCHAR(128),
    role        VARCHAR(32)
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
    PERFORM set_config('app.login_user_id', p_user_id::text, true);

    RETURN QUERY
    SELECT t.id, t.name, t.slug, tm.role
    FROM tenant_memberships tm
    JOIN tenants t ON t.id = tm.tenant_id
    WHERE tm.user_id = p_user_id
      AND tm.status = 'ACTIVE'
      AND t.status = 'ACTIVE'
    ORDER BY tm.created_at ASC;
END;
$$;

REVOKE ALL ON FUNCTION resolve_user_login_memberships(UUID) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION resolve_user_login_memberships(UUID) TO ttncrm_app;
