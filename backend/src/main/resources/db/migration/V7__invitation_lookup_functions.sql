-- V7: Controlled invitation token lookup under FORCE ROW LEVEL SECURITY
-- Allows previewing and accepting an invitation strictly by its SHA-256 token_hash
-- without granting BYPASSRLS or exposing other tenants' invitations.

CREATE POLICY tenant_invitations_token_lookup ON tenant_invitations
    FOR SELECT
    USING (
        token_hash = NULLIF(current_setting('app.invite_token_hash', true), '')
    );

CREATE OR REPLACE FUNCTION resolve_invitation_by_token_hash(p_token_hash VARCHAR)
RETURNS TABLE (
    id          UUID,
    tenant_id   UUID,
    tenant_name VARCHAR(255),
    tenant_slug VARCHAR(128),
    email       VARCHAR(255),
    role        VARCHAR(32),
    expires_at  TIMESTAMPTZ,
    accepted_at TIMESTAMPTZ
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
    PERFORM set_config('app.invite_token_hash', p_token_hash, true);

    RETURN QUERY
    SELECT ti.id, ti.tenant_id, t.name, t.slug, ti.email, ti.role, ti.expires_at, ti.accepted_at
    FROM tenant_invitations ti
    JOIN tenants t ON t.id = ti.tenant_id
    WHERE ti.token_hash = p_token_hash
      AND t.status = 'ACTIVE'
    LIMIT 1;
END;
$$;

REVOKE ALL ON FUNCTION resolve_invitation_by_token_hash(VARCHAR) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION resolve_invitation_by_token_hash(VARCHAR) TO ttncrm_app;
