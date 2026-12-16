/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.test;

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
 * Applies the test master to an empty database: the schema keeps its recorded file names, the synthetic data follows with the expected counts (ADR-047).
 */
@Testcontainers
class SyntheticDataMasterIT {
    private static final String MASTER = "db/changelog/dcis-test.changelog-master.yaml";

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:19-alpine");

    @Test
    void appliesTheMasterAndRecordsTheFileNamesOfTheSchema() throws Exception {
        // Liquibase closes its connection with the Liquibase object; the checks use a connection of their own.
        try (Connection migration = connect()) {
            // The database updater creates the schema in the cluster (ADR-047); the test creates it itself.
            try (Statement statement = migration.createStatement()) {
                statement.execute("CREATE SCHEMA IF NOT EXISTS dcis");
            }
            Database database = DatabaseFactory.getInstance()
                    .findCorrectDatabaseImplementation(new JdbcConnection(migration));
            database.setDefaultSchemaName("dcis");
            database.setLiquibaseSchemaName("dcis");
            try (Liquibase liquibase = new Liquibase(MASTER, new ClassLoaderResourceAccessor(), database)) {
                liquibase.update("");
            }
        }
        try (Connection connection = connect()) {

            // The file names are the ones the DCIS application recorded before the split (ADR-047).
            assertThat(strings(connection, "SELECT filename FROM databasechangelog ORDER BY orderexecuted"))
                    .startsWith(
                            "db/changelog/2026-12-12-001-expand.yaml",
                            "db/changelog/2026-12-14-001-expand.yaml",
                            "db/changelog/2026-12-14-002-migrate.yaml",
                            "db/changelog/2026-12-14-003-contract.yaml");

            List<String> files = strings(connection, "SELECT filename FROM databasechangelog ORDER BY orderexecuted");
            assertThat(files.getLast()).isEqualTo("db/changelog/dcis-data-test-version.yaml");
            assertThat(files.get(files.size() - 2)).isEqualTo("db/load/dcis-test-operatives.yaml");
            assertThat(strings(connection, "SELECT table_schema FROM information_schema.tables"
                    + " WHERE table_name IN ('dcis_operative', 'databasechangelog')")).containsOnly("dcis");
            assertThat(strings(connection, "SELECT labels FROM databasechangelog WHERE id = '2026-12-16-001-test-data'"))
                    .containsExactly("dcis-data-test-2.0.0");
            assertThat(strings(connection, "SELECT tag FROM databasechangelog WHERE tag IS NOT NULL ORDER BY orderexecuted").getLast())
                    .matches("dcis-data-test-\\d+\\.\\d+\\.\\d+(-SNAPSHOT)?");
            assertThat(strings(connection, "SELECT count(*) FROM dcis_operative")).containsExactly("4");
            assertThat(strings(connection, "SELECT count(*) FROM dcis_operative_history")).containsExactly("2");
            assertThat(strings(connection, "SELECT DISTINCT faction_slug FROM dcis_operative"))
                    .containsExactly("synthetic-faction");
        }
    }

    private static Connection connect() throws SQLException {
        String url = POSTGRES.getJdbcUrl();
        return DriverManager.getConnection(url + (url.contains("?") ? "&" : "?") + "currentSchema=dcis",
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
