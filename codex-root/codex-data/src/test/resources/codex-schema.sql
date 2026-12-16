-- Creates the schema codex for the tests (ADR-047). In the cluster the database updater creates it before Liquibase runs.
CREATE SCHEMA IF NOT EXISTS codex;
