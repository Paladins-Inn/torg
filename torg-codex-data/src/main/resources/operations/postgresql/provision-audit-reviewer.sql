-- Operator provisioning, not a migration. Run after db-updater in the catalog schema
-- as its owner with CREATEROLE (or pre-create the dedicated NOLOGIN role).
-- Grant membership only to authorized operational reviewers, never catalog editors.
BEGIN;
DO $review$
BEGIN
    IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname='torg_editorial_audit_reviewer') THEN
        CREATE ROLE torg_editorial_audit_reviewer NOLOGIN;
    END IF;
    EXECUTE format('GRANT USAGE ON SCHEMA %I TO torg_editorial_audit_reviewer',current_schema());
END
$review$;
REVOKE ALL ON torg_editorial_audit,torg_editorial_identity,torg_editorial_audit_review
    FROM PUBLIC,torg_editorial_audit_reviewer;
GRANT SELECT ON torg_editorial_audit_review TO torg_editorial_audit_reviewer;
COMMIT;
