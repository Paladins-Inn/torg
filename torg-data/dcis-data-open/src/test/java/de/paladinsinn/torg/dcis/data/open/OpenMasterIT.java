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
 * Applies the open master to an empty database: the schema baseline comes first, and the open data follows: the seed
 * faction {@code delphi-council} (ADR-043, ADR-047).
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

            // the schema changesets (baseline, history of ADR-053, reports, factions, cosm of the factions, missions
            // and their relatives, the contract of the personnel file, user profiles, places of a briefing, consents of
            // the registrations, API keys, time zones, arbitrations, decision points, faction images, the starter of an
            // arbitration, since when the owner owns an operative, the blocked handlers of a briefing), the version changeset of
            // dcis-data-schema, the open data (seven changesets), and the version
            // changeset of dcis-data-open; the owner of the images waits, because torg_image is missing here
            assertThat(strings(connection, "SELECT count(*) FROM databasechangelog")).containsExactly("50");
            assertThat(strings(connection, "SELECT labels FROM databasechangelog WHERE id = '2026-12-21-001-migrate'"))
                    .containsExactly("dcis-data-open-2.0.1");
            assertThat(strings(connection, "SELECT labels FROM databasechangelog WHERE id = '2026-12-21-002-migrate'"))
                    .containsExactly("dcis-data-open-2.0.1");
            assertThat(strings(connection, "SELECT filename FROM databasechangelog ORDER BY orderexecuted").getLast())
                    .isEqualTo("db/changelog/dcis-data-open-version.yaml");
            assertThat(strings(connection, "SELECT table_schema FROM information_schema.tables"
                    + " WHERE table_name IN ('dcis_operative', 'databasechangelog')")).containsOnly("dcis");
            assertThat(strings(connection, "SELECT tag FROM databasechangelog WHERE tag IS NOT NULL ORDER BY orderexecuted"))
                    .hasSize(2).allMatch(tag -> tag.matches("dcis-data-(schema|open)-\\d+\\.\\d+\\.\\d+(-SNAPSHOT)?"));
            assertThat(strings(connection, "SELECT count(*) FROM dcis_operative")).containsExactly("0");

            // the initial cosms with the IDs of the Torg Codex (ADR-043); every faction names one of them
            assertThat(strings(connection, "SELECT count(*) FROM dcis_cosm WHERE deleted IS NULL AND codex_revision IS NULL"))
                    .containsExactly("19");
            assertThat(strings(connection, "SELECT id || '|' || name FROM dcis_cosm WHERE slug IN ('core-earth', 'unknown')"
                    + " ORDER BY slug")).containsExactly("f56ffdc1-8637-4ebb-835f-4a39e24f21da|Core Earth",
                    "601c22b6-f14d-4dba-a072-0032c1e3c08e|Unknown");
            assertThat(strings(connection, "SELECT f.slug FROM dcis_faction f LEFT JOIN dcis_cosm c ON c.slug = f.cosm"
                    + " AND c.id = f.cosm_id WHERE c.id IS NULL")).isEmpty();

            // the one campaign (ADR-062); its factions exist, and the followers of Aysle stand on no side
            assertThat(strings(connection, "SELECT slug || '|' || name || '|' || ced FROM dcis_campaign"))
                    .containsExactly("delphi-council|Delphi Council|2017-04-02");
            assertThat(strings(connection, "SELECT f.side || '|' || f.faction_slug FROM dcis_campaign_faction f"
                    + " JOIN dcis_faction d ON d.slug = f.faction_slug ORDER BY f.side, f.faction_slug")).containsExactly(
                    "HERO|delphi-council", "VILLAIN|aysle", "VILLAIN|cyberpapacy", "VILLAIN|living-land",
                    "VILLAIN|nile-empire", "VILLAIN|orrorsh", "VILLAIN|pan-pacifica", "VILLAIN|tharkold");

            // the seed faction, the default faction of DCIS (ADR-043)
            assertThat(strings(connection, "SELECT id || '|' || version || '|' || slug || '|' || name || '|'"
                    + " || description || '|' || (deleted IS NULL) FROM dcis_faction"
                    + " WHERE slug = 'delphi-council'")).containsExactly(
                    "d0489453-ced8-4a79-a6fd-dcdd5bbdb725|0|delphi-council|Delphi Council|The Delphi Council is a"
                            + " Core-Earth organization. It organizes the resistance against the invaders.|true");
            // only the renamed factions of Aysle have been modified after their creation
            assertThat(strings(connection, "SELECT slug FROM dcis_faction WHERE created <> modified ORDER BY slug"))
                    .containsExactly("aysle-darkness", "aysle-light");

            // the factions of the High Lords: the slug of the faction is the slug of its cosm
            assertThat(strings(connection, "SELECT slug || '|' || name || '|' || cosm || '|' || cosm_id FROM dcis_faction"
                    + " WHERE slug <> 'delphi-council' AND deleted IS NULL AND description LIKE 'The organization of %'"
                    + " ORDER BY slug"))
                    .containsExactly("aysle|Aysle|aysle|6cf031c3-ab0a-4d12-9173-91d74f7c809f",
                            "aysle-balance|Aysle Followers of Balance|aysle|6cf031c3-ab0a-4d12-9173-91d74f7c809f",
                            "aysle-darkness|Aysle Followers of Darkness|aysle|6cf031c3-ab0a-4d12-9173-91d74f7c809f",
                            "aysle-light|Aysle Followers of Light|aysle|6cf031c3-ab0a-4d12-9173-91d74f7c809f",
                            "cyberpapacy|Cyberpapacy|cyberpapacy|68e5839e-7687-4b9e-881f-efeb0a8aeed8",
                            "living-land|Living Land|living-land|07efcfee-4fb5-4b74-bb30-bf71c927e691",
                            "nile-empire|Nile Empire|nile-empire|db0a4833-3c91-46e3-b952-dca689018840",
                            "orrorsh|Orrorsh|orrorsh|af5b89f6-755a-4c5d-bc4b-f0d72251cdd1",
                            "pan-pacifica|Pan-Pacifica|pan-pacifica|ac0f5890-cfe3-4a06-8b92-3b46d630544d",
                            "tharkold|Tharkold|tharkold|59e13c3d-c815-4c40-af50-8b788ecb43ff");
            // the factions of Aysle carry their new names in every text
            assertThat(strings(connection, "SELECT slug || '|' || system_name FROM dcis_faction WHERE cosm = 'aysle'"
                    + " ORDER BY slug")).containsExactly("aysle|Rolls of the High Court", "aysle-balance|Balance Chronicle",
                    "aysle-darkness|Darkness Tomb", "aysle-light|Followers of Light Library");
            assertThat(strings(connection, "SELECT count(*) FROM dcis_faction WHERE name || description || system_name"
                    + " LIKE '%Council of%' AND cosm = 'aysle'")).containsExactly("0");
            // the seed faction keeps the default cosm of the schema
            assertThat(strings(connection, "SELECT cosm || '|' || cosm_id FROM dcis_faction"
                    + " WHERE slug = 'delphi-council'")).containsExactly("core-earth|f56ffdc1-8637-4ebb-835f-4a39e24f21da");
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
