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
 * Applies the test master to an empty database: the schema baseline comes first, the synthetic data follows with the expected counts (ADR-047).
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

            // The schema baseline comes first (ADR-047).
            assertThat(strings(connection, "SELECT filename FROM databasechangelog ORDER BY orderexecuted"))
                    .startsWith("db/changelog/2026-12-17-001-baseline.yaml");

            List<String> files = strings(connection, "SELECT filename FROM databasechangelog ORDER BY orderexecuted")
                    .stream().distinct().toList();
            assertThat(files.getLast()).isEqualTo("db/changelog/dcis-data-test-version.yaml");
            // the campaign data names the operatives, so it comes after them
            assertThat(files.get(files.size() - 2)).isEqualTo("db/load/dcis-test-campaign.yaml");
            assertThat(files.get(files.size() - 3)).isEqualTo("db/load/dcis-test-operatives.yaml");
            // the user profiles come before the operatives, briefings, and reports they own (ADR-056)
            assertThat(files.get(files.size() - 4)).isEqualTo("db/load/dcis-test-user-profiles.yaml");
            // the factions come before the operatives, which name their faction
            assertThat(files.get(files.size() - 5)).isEqualTo("db/load/dcis-test-factions.yaml");
            assertThat(strings(connection, "SELECT labels FROM databasechangelog WHERE id = '2026-12-21-001-test-data'"))
                    .containsExactly("dcis-data-test-2.0.1");
            assertThat(strings(connection, "SELECT table_schema FROM information_schema.tables"
                    + " WHERE table_name IN ('dcis_operative', 'databasechangelog')")).containsOnly("dcis");
            assertThat(strings(connection, "SELECT labels FROM databasechangelog WHERE id = '2026-12-16-001-test-data'"))
                    .containsExactly("dcis-data-test-2.0.0");
            assertThat(strings(connection, "SELECT tag FROM databasechangelog WHERE tag IS NOT NULL ORDER BY orderexecuted").getLast())
                    .matches("dcis-data-test-\\d+\\.\\d+\\.\\d+(-SNAPSHOT)?");
            assertThat(strings(connection, "SELECT count(*) FROM dcis_operative")).containsExactly("4");
            // the user profiles own the operatives and command the briefing and the report (ADR-056)
            assertThat(strings(connection, "SELECT p.user_name || '|' || count(o.id) FROM dcis_user_profile p"
                    + " LEFT JOIN dcis_operative o ON o.owner_profile_id = p.id GROUP BY p.user_name"
                    + " ORDER BY p.user_name")).containsExactly("test-commander|0", "test-player-a|2", "test-player-b|2");
            assertThat(strings(connection, "SELECT p.user_name FROM dcis_briefing b"
                    + " JOIN dcis_user_profile p ON p.id = b.commander_profile_id")).containsExactly("test-commander");
            assertThat(strings(connection, "SELECT p.user_name FROM dcis_report r"
                    + " JOIN dcis_user_profile p ON p.id = r.commander_profile_id")).containsExactly("test-commander");
            // the former personnel file is dropped by the schema (ADR-033)
            assertThat(strings(connection, "SELECT count(*) FROM information_schema.tables WHERE table_schema = 'dcis'"
                    + " AND table_name IN ('dcis_operative_history', 'dcis_operative_report')")).containsExactly("0");
            assertThat(strings(connection, "SELECT count(*) FROM dcis_mission")).containsExactly("1");
            assertThat(strings(connection, "SELECT status FROM dcis_briefing_participant ORDER BY status"))
                    .containsExactly("CONFIRMED", "TENTATIVE");
            assertThat(strings(connection, "SELECT success FROM dcis_operative_debrief")).containsExactly("OUTSTANDING");
            assertThat(strings(connection, "SELECT r.name || '|' || n.name FROM dcis_report r"
                    + " JOIN dcis_note_to_operatives n ON n.id = r.note_id")).containsExactly("SYN Report|SYN Rumour");
            assertThat(strings(connection, "SELECT DISTINCT faction_slug FROM dcis_operative"))
                    .containsExactly("synthetic-faction");
            // the seed faction of the open data and two invented factions (ADR-043); the operatives belong to
            // synthetic-faction
            assertThat(strings(connection, "SELECT slug || '|' || name || '|' || (deleted IS NULL) FROM dcis_faction"
                    + " ORDER BY slug")).containsExactly("delphi-council|Delphi Council|true",
                    "other-faction|Other Faction|true", "synthetic-faction|Synthetic Faction|true");
            assertThat(strings(connection, "SELECT slug || '|' || cosm || '|' || cosm_id FROM dcis_faction ORDER BY slug"))
                    .containsExactly("delphi-council|core-earth|f56ffdc1-8637-4ebb-835f-4a39e24f21da",
                            "other-faction|tharkold|59e13c3d-c815-4c40-af50-8b788ecb43ff",
                            "synthetic-faction|core-earth|f56ffdc1-8637-4ebb-835f-4a39e24f21da");
            assertThat(strings(connection, "SELECT description FROM dcis_faction WHERE slug = 'delphi-council'"))
                    .containsExactly("The Delphi Council is a Core-Earth organization. It organizes the resistance"
                            + " against the invaders.");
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
