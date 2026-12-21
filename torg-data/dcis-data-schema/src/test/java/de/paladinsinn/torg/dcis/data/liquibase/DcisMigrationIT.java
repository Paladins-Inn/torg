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
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Applies the schema master to an empty schema {@code dcis} and checks the final schema of the operatives (ADR-041,
 * ADR-043) that the schema baseline {@code 2026-12-17-001-baseline} creates (ADR-047): the columns with their defaults
 * and {@code NOT NULL} constraints, the unique constraints, the indexes, and the cascading personnel file. A second
 * run applies nothing. The table of the factions enforces the slug rule and holds no data.
 */
@Testcontainers
class DcisMigrationIT {
    private static final String CHANGELOG = "db/changelog/dcis-schema.changelog-master.yaml";

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:19-alpine");

    @Test
    void theBaselineCreatesTheFinalSchemaAndASecondRunAppliesNothing() throws Exception {
        try (Connection connection = connect()) {
            // The database updater creates the schema in the cluster (ADR-047); the test creates it itself.
            try (Statement statement = connection.createStatement()) {
                statement.execute("CREATE SCHEMA IF NOT EXISTS dcis");
            }
            migrate();
            int applied = count(connection, "SELECT count(*) FROM databasechangelog");

            // the baseline, the later changesets, and the version tag of dcis-data-schema (torg-images is not on the
            // test classpath)
            assertThat(strings(connection, "SELECT id FROM databasechangelog ORDER BY orderexecuted"))
                    .containsExactly("2026-12-17-001-baseline", "2026-12-21-001-expand", "2026-12-21-002-expand",
                            "2026-12-21-003-expand", "dcis-data-version");
            assertThat(strings(connection, "SELECT table_name FROM information_schema.tables"
                    + " WHERE table_schema = 'dcis' AND table_name LIKE 'dcis_%' ORDER BY table_name"))
                    .containsExactly("dcis_faction", "dcis_operative", "dcis_operative_history",
                            "dcis_operative_report");
            assertThat(count(connection, "SELECT count(*) FROM information_schema.tables WHERE table_schema = 'public'"))
                    .isZero();
            assertThat(columns(connection, "dcis_operative")).containsExactly(
                    "id", "version", "created", "modified", "deleted", "namespace", "name", "xp", "money",
                    "description", "notes", "faction_slug", "cosm_slug", "occupation", "portrait_url");
            assertThat(columns(connection, "dcis_operative_history")).containsExactly(
                    "operative_id", "created", "modified", "deleted", "mission_uid", "mission_name", "mission_date",
                    "xp", "payment", "success", "report");
            assertThat(strings(connection, "SELECT indexname FROM pg_indexes WHERE schemaname = 'dcis'"
                    + " AND tablename LIKE 'dcis_%' ORDER BY indexname")).containsExactly(
                    "dcis_faction_pk", "dcis_faction_slug_uk", "dcis_operative_faction_idx",
                    "dcis_operative_history_operative_mission_uk",
                    "dcis_operative_namespace_idx", "dcis_operative_namespace_name_uk", "dcis_operative_pk",
                    "dcis_operative_report_operative_report_uk");
            // the reports of the personnel file mirror the missions
            assertThat(columns(connection, "dcis_operative_report")).containsExactly(
                    "operative_id", "created", "modified", "deleted", "report_uid", "report_name", "report_date",
                    "xp", "payment", "success", "report");

            // the history of all data objects (ADR-053): one table, no foreign key, an index for the display
            assertThat(columns(connection, "history_entry")).containsExactly(
                    "id", "owner_type", "owner_id", "creator", "type", "data", "created", "modified", "deleted");
            assertThat(strings(connection, "SELECT indexname FROM pg_indexes WHERE schemaname = 'dcis'"
                    + " AND tablename = 'history_entry' ORDER BY indexname"))
                    .containsExactly("history_entry_owner_idx", "history_entry_pk");
            assertThat(strings(connection, "SELECT indexdef FROM pg_indexes WHERE schemaname = 'dcis'"
                    + " AND indexname = 'history_entry_owner_idx'"))
                    .singleElement().asString().contains("(owner_type, owner_id, created)");
            assertThat(count(connection, "SELECT count(*) FROM information_schema.table_constraints"
                    + " WHERE table_schema = 'dcis' AND table_name = 'history_entry'"
                    + " AND constraint_type = 'FOREIGN KEY'")).isZero();

            // defaults and NOT NULL of faction_slug and cosm_slug (ADR-041, ADR-043)
            UUID defaulted = UUID.randomUUID();
            insertOperative(connection, defaulted, "Defaulted");
            assertThat(select(connection, defaulted, "faction_slug")).isEqualTo("delphi-council");
            assertThat(select(connection, defaulted, "cosm_slug")).isEqualTo("core-earth");
            assertThat(select(connection, defaulted, "xp")).isEqualTo("0");
            assertThat(select(connection, defaulted, "money")).isEqualTo("0");
            assertThat(select(connection, defaulted, "occupation")).isNull();
            assertThat(select(connection, defaulted, "portrait_url")).isNull();
            try (PreparedStatement insert = connection.prepareStatement(
                    "INSERT INTO dcis_operative (id, version, created, namespace, name, faction_slug) "
                            + "VALUES (?, 0, now(), 'synthetic-player', 'NoFaction', NULL)")) {
                insert.setObject(1, UUID.randomUUID());
                assertThatThrownBy(insert::executeUpdate).isInstanceOf(SQLException.class);
            }
            assertThatThrownBy(() -> insertOperative(connection, UUID.randomUUID(), "Defaulted"))
                    .isInstanceOf(SQLException.class).hasMessageContaining("dcis_operative_namespace_name_uk");

            // the personnel file: defaults, one entry per mission, removed with its operative
            UUID mission = UUID.randomUUID();
            insertHistoryEntry(connection, defaulted, mission);
            assertThat(strings(connection, "SELECT xp || '/' || payment || '/' || success FROM dcis_operative_history"))
                    .containsExactly("5/200/NONE");
            assertThatThrownBy(() -> insertHistoryEntry(connection, defaulted, mission))
                    .isInstanceOf(SQLException.class)
                    .hasMessageContaining("dcis_operative_history_operative_mission_uk");
            UUID report = UUID.randomUUID();
            insertReportEntry(connection, defaulted, report);
            assertThat(strings(connection, "SELECT xp || '/' || payment || '/' || success FROM dcis_operative_report"))
                    .containsExactly("5/200/NONE");
            assertThatThrownBy(() -> insertReportEntry(connection, defaulted, report))
                    .isInstanceOf(SQLException.class)
                    .hasMessageContaining("dcis_operative_report_operative_report_uk");
            try (Statement statement = connection.createStatement()) {
                statement.execute("DELETE FROM dcis_operative");
            }
            assertThat(count(connection, "SELECT count(*) FROM dcis_operative_history")).isZero();
            assertThat(count(connection, "SELECT count(*) FROM dcis_operative_report")).isZero();

            migrate();
            assertThat(count(connection, "SELECT count(*) FROM databasechangelog")).isEqualTo(applied);
        }
    }

    @Test
    void theFactionTableHoldsNoDataAndEnforcesTheSlugRule() throws Exception {
        try (Connection connection = connect()) {
            try (Statement statement = connection.createStatement()) {
                statement.execute("CREATE SCHEMA IF NOT EXISTS dcis");
            }
            migrate();

            // the factions (ADR-043): UUID, immutable slug, name, description, and the audit fields
            assertThat(columns(connection, "dcis_faction")).containsExactly(
                    "id", "version", "created", "modified", "deleted", "slug", "name", "description");
            // the schema holds no data; the seed faction is open data of dcis-data-open (ADR-047)
            assertThat(count(connection, "SELECT count(*) FROM dcis_faction")).isZero();

            UUID valid = UUID.randomUUID();
            insertFaction(connection, valid, "syn-faction");
            assertThat(strings(connection, "SELECT version || '/' || slug FROM dcis_faction"))
                    .containsExactly("0/syn-faction");
            insertFaction(connection, UUID.randomUUID(), "a1");
            // a slug that only contains the reserved slug new is an ordinary slug
            insertFaction(connection, UUID.randomUUID(), "news");
            insertFaction(connection, UUID.randomUUID(), "new-faction");

            // the slug rule of FactionSlug: no UUID shape, not the reserved slug new, a lower-case letter first, 2 to
            // 63 characters
            for (String slug : new String[] {"a3f1b2c4-0000-4000-8000-000000000001", "Syn-Faction", "1abc", "a",
                    "-x", "new"}) {
                assertThatThrownBy(() -> insertFaction(connection, UUID.randomUUID(), slug))
                        .as(slug)
                        .isInstanceOf(SQLException.class).hasMessageContaining("dcis_faction_slug_ck");
            }
            assertThatThrownBy(() -> insertFaction(connection, UUID.randomUUID(), "a" + "b".repeat(63)))
                    .isInstanceOf(SQLException.class);
            // a slug is never reused, not even the one of a deleted faction
            assertThatThrownBy(() -> insertFaction(connection, UUID.randomUUID(), "syn-faction"))
                    .isInstanceOf(SQLException.class).hasMessageContaining("dcis_faction_slug_uk");
            try (PreparedStatement insert = connection.prepareStatement(
                    "INSERT INTO dcis_faction (id, created, slug, name) VALUES (?, now(), 'syn-nameless', NULL)")) {
                insert.setObject(1, UUID.randomUUID());
                assertThatThrownBy(insert::executeUpdate).isInstanceOf(SQLException.class);
            }
        }
    }

    /** Applies the schema master; Liquibase closes its own connection with the Liquibase object. */
    private static void migrate() throws Exception {
        Database database = DatabaseFactory.getInstance()
                .findCorrectDatabaseImplementation(new JdbcConnection(connect()));
        database.setDefaultSchemaName("dcis");
        database.setLiquibaseSchemaName("dcis");
        try (Liquibase liquibase = new Liquibase(CHANGELOG, new ClassLoaderResourceAccessor(), database)) {
            liquibase.update("");
        }
    }

    private static Connection connect() throws SQLException {
        String url = POSTGRES.getJdbcUrl();
        return DriverManager.getConnection(url + (url.contains("?") ? "&" : "?") + "currentSchema=dcis",
                POSTGRES.getUsername(), POSTGRES.getPassword());
    }

    private static void insertOperative(final Connection connection, final UUID id, final String name)
            throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO dcis_operative (id, version, created, namespace, name) "
                        + "VALUES (?, 0, now(), 'synthetic-player', ?)")) {
            insert.setObject(1, id);
            insert.setString(2, name);
            insert.executeUpdate();
        }
    }

    private static void insertFaction(final Connection connection, final UUID id, final String slug)
            throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO dcis_faction (id, created, slug, name, description) "
                        + "VALUES (?, now(), ?, 'Synthetic Faction', 'Invented faction for tests.')")) {
            insert.setObject(1, id);
            insert.setString(2, slug);
            insert.executeUpdate();
        }
    }

    private static void insertHistoryEntry(final Connection connection, final UUID operative, final UUID mission)
            throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO dcis_operative_history (operative_id, created, mission_uid, mission_name, mission_date) "
                        + "VALUES (?, now(), ?, 'Synthetic Mission', now())")) {
            insert.setObject(1, operative);
            insert.setObject(2, mission);
            insert.executeUpdate();
        }
    }

    private static void insertReportEntry(final Connection connection, final UUID operative, final UUID report)
            throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO dcis_operative_report (operative_id, created, report_uid, report_name, report_date) "
                        + "VALUES (?, now(), ?, 'Synthetic Report', now())")) {
            insert.setObject(1, operative);
            insert.setObject(2, report);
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

    private static List<String> columns(final Connection connection, final String table) throws SQLException {
        return strings(connection, "SELECT column_name FROM information_schema.columns WHERE table_schema = 'dcis'"
                + " AND table_name = '" + table + "' ORDER BY ordinal_position");
    }

    private static int count(final Connection connection, final String sql) throws SQLException {
        return Integer.parseInt(strings(connection, sql).getFirst());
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
