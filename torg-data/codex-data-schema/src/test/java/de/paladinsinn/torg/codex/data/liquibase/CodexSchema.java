/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.liquibase;

import liquibase.integration.spring.SpringLiquibase;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Test helper for the schema {@code codex} (ADR-047): all database objects of the Torg Codex, including the tables of
 * Liquibase, live in this schema. In the cluster the database updater creates it; the tests create it themselves.
 */
final class CodexSchema {
    /** Name of the schema of the Torg Codex. */
    static final String NAME = "codex";

    private CodexSchema() {
    }

    /**
     * Creates the schema {@code codex} in the database of the container and returns a data source whose connections
     * use it as current schema.
     */
    static DriverManagerDataSource dataSource(final PostgreSQLContainer<?> postgres) {
        new JdbcTemplate(new DriverManagerDataSource(postgres.getJdbcUrl(), postgres.getUsername(),
                postgres.getPassword())).execute("CREATE SCHEMA IF NOT EXISTS " + NAME);
        String url = postgres.getJdbcUrl();
        return new DriverManagerDataSource(url + (url.contains("?") ? "&" : "?") + "currentSchema=" + NAME,
                postgres.getUsername(), postgres.getPassword());
    }

    /** Applies the changelog to the schema {@code codex}, the tables of Liquibase included. */
    static void migrate(final DriverManagerDataSource source, final String changeLog) throws Exception {
        SpringLiquibase migration = new SpringLiquibase();
        migration.setDataSource(source);
        migration.setChangeLog(changeLog);
        migration.setDefaultSchema(NAME);
        migration.setLiquibaseSchema(NAME);
        migration.afterPropertiesSet();
    }
}
