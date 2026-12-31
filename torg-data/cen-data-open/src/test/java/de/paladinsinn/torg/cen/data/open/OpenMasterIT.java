/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.data.open;

import liquibase.Liquibase;
import liquibase.database.Database;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Applies the open master to an empty schema {@code cen}: the schema comes first, the version tags of the schema and of
 * the open data follow, and the tables of CEN stay empty (ADR-047, ADR-065).
 */
@Testcontainers
class OpenMasterIT {
    private static final String MASTER = "db/changelog/cen-open.changelog-master.yaml";

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:19-alpine");

    @Test
    void appliesTheMasterWithTheVersionTags() throws Exception {
        try (Connection migration = connect()) {
            try (Statement statement = migration.createStatement()) {
                statement.execute("CREATE SCHEMA IF NOT EXISTS cen");
            }
            Database database = DatabaseFactory.getInstance()
                    .findCorrectDatabaseImplementation(new JdbcConnection(migration));
            database.setDefaultSchemaName("cen");
            database.setLiquibaseSchemaName("cen");
            try (Liquibase liquibase = new Liquibase(MASTER, new ClassLoaderResourceAccessor(), database)) {
                liquibase.update("");
            }
        }
        try (Connection connection = connect()) {
            assertThat(strings(connection, "SELECT filename FROM databasechangelog ORDER BY orderexecuted"))
                    .containsExactly("db/changelog/2026-12-27-001-expand.yaml",
                            "db/changelog/2026-12-27-002-expand.yaml",
                            "db/changelog/2026-12-27-003-expand.yaml",
                            "db/changelog/2026-12-28-001-expand.yaml", "db/changelog/2026-12-28-002-migrate.yaml",
                            "db/changelog/2026-12-28-003-expand.yaml",
                            "db/changelog/2026-12-29-001-expand.yaml", "db/changelog/2026-12-29-002-migrate.yaml",
                            "db/changelog/2026-12-31-001-expand.yaml", "db/changelog/2026-12-31-002-expand.yaml",
                            "db/changelog/2026-12-31-003-expand.yaml",
                            "db/changelog/cen-data-schema-version.yaml", "db/changelog/cen-data-open-version.yaml");
            assertThat(strings(connection, "SELECT tag FROM databasechangelog WHERE tag IS NOT NULL ORDER BY orderexecuted"))
                    .hasSize(2).allMatch(tag -> tag.matches("cen-data-(schema|open)-\\d+\\.\\d+\\.\\d+(-SNAPSHOT)?"));
            assertThat(strings(connection, "SELECT table_schema FROM information_schema.tables"
                    + " WHERE table_name IN ('cen_article', 'databasechangelog')")).containsOnly("cen");
            assertThat(strings(connection, "SELECT count(*) FROM cen_article")).containsExactly("0");
        }
    }

    private static Connection connect() throws SQLException {
        String url = POSTGRES.getJdbcUrl();
        return DriverManager.getConnection(url + (url.contains("?") ? "&" : "?") + "currentSchema=cen",
                POSTGRES.getUsername(), POSTGRES.getPassword());
    }

    private static List<String> strings(final Connection connection, final String sql) throws SQLException {
        List<String> values = new ArrayList<>();
        try (Statement statement = connection.createStatement(); ResultSet result = statement.executeQuery(sql)) {
            while (result.next()) {
                values.add(result.getString(1));
            }
        }
        return values;
    }
}
