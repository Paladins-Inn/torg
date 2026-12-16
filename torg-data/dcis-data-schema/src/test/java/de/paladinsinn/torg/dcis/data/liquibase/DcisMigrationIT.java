/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.liquibase;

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
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Applies the 2026-12-14 changesets (ADR-041: expand, migrate, contract) to a database that already holds operatives
 * of the old schema (2026-12-12 baseline) and checks the backfill and the final schema.
 */
@Testcontainers
class DcisMigrationIT {
    private static final String CHANGELOG = "db/changelog/dcis.changelog-master.yaml";

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:19-alpine");

    @Test
    void migratesOperativesOfTheOldSchema() throws Exception {
        String url = POSTGRES.getJdbcUrl();
        try (Connection connection = DriverManager.getConnection(
                url + (url.contains("?") ? "&" : "?") + "currentSchema=dcis",
                POSTGRES.getUsername(), POSTGRES.getPassword())) {
            // The database updater creates the schema in the cluster (ADR-047); the test creates it itself.
            try (java.sql.Statement statement = connection.createStatement()) {
                statement.execute("CREATE SCHEMA IF NOT EXISTS dcis");
            }
            Database database = DatabaseFactory.getInstance()
                    .findCorrectDatabaseImplementation(new JdbcConnection(connection));
            database.setDefaultSchemaName("dcis");
            database.setLiquibaseSchemaName("dcis");
            try (Liquibase liquibase = new Liquibase(CHANGELOG, new ClassLoaderResourceAccessor(), database)) {
                // only the baseline (2026-12-12-001-expand)
                liquibase.update(1, "");
                Map<String, String> expected = new LinkedHashMap<>();
                expected.put("f56ffdc1-8637-4ebb-835f-4a39e24f21da", "core-earth");
                expected.put("6cf031c3-ab0a-4d12-9173-91d74f7c809f", "aysle");
                expected.put("c8c5c75e-af0b-449c-b81c-77cdef9bed26", "aysle-tharkold");
                expected.put("601c22b6-f14d-4dba-a072-0032c1e3c08e", "unknown");
                expected.put(UUID.randomUUID().toString(), "core-earth");

                Map<UUID, String> expectedByOperative = new LinkedHashMap<>();
                int index = 0;
                for (Map.Entry<String, String> entry : expected.entrySet()) {
                    UUID id = UUID.randomUUID();
                    insertOldOperative(connection, id, "Operative-" + index++, entry.getKey());
                    expectedByOperative.put(id, entry.getValue());
                }

                // expand, migrate, contract
                liquibase.update("");

                for (Map.Entry<UUID, String> entry : expectedByOperative.entrySet()) {
                    assertThat(select(connection, entry.getKey(), "faction_slug")).isEqualTo("delphi-council");
                    assertThat(select(connection, entry.getKey(), "cosm_slug")).isEqualTo(entry.getValue());
                    assertThat(select(connection, entry.getKey(), "occupation")).isNull();
                    assertThat(select(connection, entry.getKey(), "portrait_url")).isNull();
                }
                assertThat(columns(connection)).contains("faction_slug", "cosm_slug", "occupation", "portrait_url")
                        .doesNotContain("cosm_id", "cosm_name");

                // the contract: NOT NULL with defaults
                UUID defaulted = UUID.randomUUID();
                try (PreparedStatement insert = connection.prepareStatement(
                        "INSERT INTO dcis_operative (id, version, created, namespace, name) VALUES (?, 0, now(), 'ns1', 'Defaulted')")) {
                    insert.setObject(1, defaulted);
                    insert.executeUpdate();
                }
                assertThat(select(connection, defaulted, "faction_slug")).isEqualTo("delphi-council");
                assertThat(select(connection, defaulted, "cosm_slug")).isEqualTo("core-earth");
                try (PreparedStatement insert = connection.prepareStatement(
                        "INSERT INTO dcis_operative (id, version, created, namespace, name, faction_slug) "
                                + "VALUES (?, 0, now(), 'ns1', 'NoFaction', NULL)")) {
                    insert.setObject(1, UUID.randomUUID());
                    assertThatThrownBy(insert::executeUpdate).isInstanceOf(SQLException.class);
                }
            }
        }
    }

    private static void insertOldOperative(
            final Connection connection, final UUID id, final String name, final String cosmId) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO dcis_operative (id, version, created, namespace, name, cosm_id, cosm_name, xp, money) "
                        + "VALUES (?, 0, now(), 'tester42', ?, ?::uuid, 'Old Cosm', 10, 20)")) {
            insert.setObject(1, id);
            insert.setString(2, name);
            insert.setString(3, cosmId);
            insert.executeUpdate();
        }
    }

    private static String select(final Connection connection, final UUID id, final String column)
            throws SQLException {
        try (PreparedStatement query = connection.prepareStatement(
                "SELECT " + column + " FROM dcis_operative WHERE id = ?")) {
            query.setObject(1, id);
            try (ResultSet result = query.executeQuery()) {
                assertThat(result.next()).isTrue();
                return result.getString(1);
            }
        }
    }

    private static java.util.List<String> columns(final Connection connection) throws SQLException {
        java.util.List<String> columns = new java.util.ArrayList<>();
        try (PreparedStatement query = connection.prepareStatement(
                "SELECT column_name FROM information_schema.columns WHERE table_schema = 'dcis' AND table_name = 'dcis_operative'");
             ResultSet result = query.executeQuery()) {
            while (result.next()) {
                columns.add(result.getString(1));
            }
        }
        return columns;
    }
}
