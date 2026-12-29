/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.data.liquibase;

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
 * The Core Earth Date (CED) of the objects that CEN stored before it knew the CED (ADR-065): the operatives get a day, and
 * the other objects wait for the next event of the DCIS.
 */
@Testcontainers
class CoreEarthDateMigrationIT {
    private static final String CHANGELOG = "db/changelog/cen-schema.changelog-master.yaml";

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:19-alpine");

    @Test
    void onlyTheOperativesOfBeforeGetADay() throws Exception {
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            statement.execute("CREATE SCHEMA IF NOT EXISTS cen");
            migrate();
            for (String[] source : new String[][] {{"MISSION", "d1", "NULL"}, {"OPERATIVE", "d2", "NULL"},
                {"OPERATIVE", "d3", "'2018-03-09'"}}) {
                statement.execute("INSERT INTO cen_source (kind, source_id, version, fingerprint, received, ced) VALUES ('"
                        + source[0] + "', " + id(source[1]) + ", 1, 'x', now(), " + source[2] + ")");
            }
            statement.execute("DELETE FROM databasechangelog WHERE id = '2026-12-29-002-migrate'");

            migrate();

            assertThat(strings(connection, "SELECT concat_ws(' ', kind, coalesce(ced::text, '-'), ced_assigned)"
                    + " FROM cen_source ORDER BY source_id")).containsExactly("MISSION - f", "OPERATIVE 2018-03-01 t",
                            "OPERATIVE 2018-03-09 f");
        }
    }

    private static String id(final String end) {
        return "'00000000-0000-4000-8000-0000000000" + end + "'";
    }

    private static void migrate() throws Exception {
        Database database = DatabaseFactory.getInstance()
                .findCorrectDatabaseImplementation(new JdbcConnection(connect()));
        database.setDefaultSchemaName("cen");
        database.setLiquibaseSchemaName("cen");
        try (Liquibase liquibase = new Liquibase(CHANGELOG, new ClassLoaderResourceAccessor(), database)) {
            liquibase.update("");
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
