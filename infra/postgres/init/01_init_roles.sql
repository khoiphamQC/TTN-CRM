-- Initialize dedicated roles for Flyway (owner/migrator) and Runtime App (RLS-enforced)
-- Runs automatically on fresh PostgreSQL volume initialization.

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'ttncrm_migrator') THEN
        CREATE ROLE ttncrm_migrator WITH LOGIN PASSWORD 'migrator_dev_only' NOSUPERUSER NOCREATEDB NOCREATEROLE;
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'ttncrm_app') THEN
        CREATE ROLE ttncrm_app WITH LOGIN PASSWORD 'app_dev_only' NOSUPERUSER NOCREATEDB NOCREATEROLE NOBYPASSRLS;
    END IF;
END
$$;

-- Allow migrator to own and manage objects in public schema
GRANT ALL ON SCHEMA public TO ttncrm_migrator;
GRANT USAGE ON SCHEMA public TO ttncrm_app;

-- Any table/sequence created by ttncrm_migrator in public schema is usable by ttncrm_app
-- Row-Level Security (FORCE ROW LEVEL SECURITY) still applies to ttncrm_app
ALTER DEFAULT PRIVILEGES FOR ROLE ttncrm_migrator IN SCHEMA public
    GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO ttncrm_app;

ALTER DEFAULT PRIVILEGES FOR ROLE ttncrm_migrator IN SCHEMA public
    GRANT USAGE, SELECT ON SEQUENCES TO ttncrm_app;
