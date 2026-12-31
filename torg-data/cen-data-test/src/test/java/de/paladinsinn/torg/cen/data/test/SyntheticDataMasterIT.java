/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.data.test;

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
 * Applies the test master to an empty schema {@code cen}: the schema comes first, the synthetic data follows with the
 * expected counts, and the version tag of the test data comes last (ADR-047).
 */
@Testcontainers
class SyntheticDataMasterIT {
    private static final String MASTER = "db/changelog/cen-test.changelog-master.yaml";

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:19-alpine");

    @Test
    void appliesTheMasterWithTheSyntheticNews() throws Exception {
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
                            "db/changelog/cen-data-schema-version.yaml", "db/load/cen-test-news.yaml",
                            "db/changelog/cen-data-test-version.yaml");
            assertThat(strings(connection, "SELECT labels FROM databasechangelog WHERE id = '2026-12-27-001-test-data'"))
                    .containsExactly("cen-data-test-0.1.0");
            assertThat(strings(connection, "SELECT tag FROM databasechangelog WHERE tag IS NOT NULL"
                    + " ORDER BY orderexecuted").getLast()).matches("cen-data-test-\\d+\\.\\d+\\.\\d+(-SNAPSHOT)?");
            assertThat(strings(connection, "SELECT kind || '|' || name FROM cen_source ORDER BY kind"))
                    .containsExactly("DECISION_POINT|SYN Decision Point", "MISSION|SYN Mission");
            assertThat(strings(connection, "SELECT faction_slug || '|' || source_kind || '|' || state FROM cen_article"
                    + " ORDER BY faction_slug")).containsExactly("delphi-council|DECISION_POINT|RELEASED",
                    "synthetic-faction|MISSION|DRAFT");
            assertThat(strings(connection, "SELECT count(*) FROM cen_article_variant")).containsExactly("2");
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
