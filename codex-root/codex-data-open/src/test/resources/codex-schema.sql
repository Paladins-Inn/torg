-- Copyright (c) 2026 Roland T. Lichti
-- SPDX-License-Identifier: AGPL-3.0-or-later
-- Creates the schema codex for the tests (ADR-047). In the cluster the database updater creates it before Liquibase runs.
CREATE SCHEMA IF NOT EXISTS codex;
