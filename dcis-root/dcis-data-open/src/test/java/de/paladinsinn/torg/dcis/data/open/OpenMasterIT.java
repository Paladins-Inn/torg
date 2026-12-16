/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.open;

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
 * Applies the open master to an empty database: the schema keeps its recorded file names and DCIS holds no open data yet (ADR-047).
 */
@Testcontainers
class OpenMasterIT {
    private static final String MASTER = "db/changelog/dcis-open.changelog-master.yaml";

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:19-alpine");

    @Test
    void appliesTheMasterAndRecordsTheFileNamesOfTheSchema() throws Exception {
        // Liquibase closes its connection with the Liquibase object; the checks use a connection of their own.
        try (Connection migration = connect()) {
            Database database = DatabaseFactory.getInstance()
                    .findCorrectDatabaseImplementation(new JdbcConnection(migration));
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

            assertThat(strings(connection, "SELECT count(*) FROM databasechangelog")).containsExactly("4");
            assertThat(strings(connection, "SELECT count(*) FROM dcis_operative")).containsExactly("0");
        }
    }

    private static Connection connect() throws SQLException {
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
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
