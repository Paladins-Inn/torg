-- Copyright (c) 2026 Roland T. Lichti
-- SPDX-License-Identifier: AGPL-3.0-or-later
-- The database updater creates the schema of DCIS in the cluster (ADR-047); the Testcontainers database gets it
-- before the first connection, because Liquibase of a service connection uses its own connection.
CREATE SCHEMA IF NOT EXISTS dcis;
