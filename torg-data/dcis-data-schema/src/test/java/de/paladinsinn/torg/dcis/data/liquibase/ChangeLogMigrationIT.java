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

import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The start of the change log of the DCIS on existing data (ADR-066): without the revisions of {@code torg-persistence} the
 * audit tables wait; with them, every data object and every user profile gets its present state as the first revision. A
 * second run changes nothing.
 *
 * <p>The core modules are no dependencies of this module; the test reads their changelogs from the sources, like the stage
 * script of the schema image does. All data is synthetic.</p>
 */
@Testcontainers
class ChangeLogMigrationIT {
    private static final String CHANGELOG = "db/changelog/dcis-schema.changelog-master.yaml";
    private static final File TORG_SECURITY = new File("../../core-root/torg-security/src/main/resources");
    private static final File TORG_PERSISTENCE = new File("../../core-root/torg-persistence/src/main/resources");
    private static final String SCHEMA = "dcis";
    /** The columns whose audit column does not take every value of the table (ADR-066). */
    private static final String NARROW_AUDIT_COLUMNS = "SELECT b.table_name || '.' || b.column_name FROM information_schema.columns b"
            + " JOIN information_schema.columns a ON a.table_schema = b.table_schema AND a.table_name = b.table_name || '_aud'"
            + " AND a.column_name = b.column_name WHERE b.table_schema = current_schema()"
            + " AND a.data_type <> 'text' AND (a.data_type <> b.data_type"
            + " OR coalesce(a.character_maximum_length, 0) < coalesce(b.character_maximum_length, 0)"
            + " OR coalesce(a.numeric_precision, 0) < coalesce(b.numeric_precision, 0)) ORDER BY 1";
    private static final String ID = "'92000000-0000-4000-8000-0000000000%s'";
    private static final String PROFILE = ID.formatted("01");
    private static final String OTHER = ID.formatted("02");

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:19-alpine");

    @Test
    void theExistingObjectsStartWithTheirPresentState() throws Exception {
        try (Connection connection = connect()) {
            execute(connection, "CREATE SCHEMA IF NOT EXISTS " + SCHEMA);
            migrate(TORG_SECURITY);
            assertThat(tables(connection)).as("without torg-persistence").isEmpty();
            insertData(connection);

            migrate(TORG_SECURITY, TORG_PERSISTENCE);

            // Every audited table with its rows: the first revision holds each row once.
            assertThat(tables(connection)).hasSize(23);
            assertThat(strings(connection, NARROW_AUDIT_COLUMNS)).isEmpty();
            for (String table : tables(connection)) {
                if (table.startsWith("dcis_campaign")) {
                    // The campaign is new together with its audit tables; a data load brings it (ADR-062).
                    continue;
                }
                assertThat(strings(connection, "SELECT count(*) FROM " + table))
                        .as(table).isEqualTo(strings(connection, "SELECT count(*) FROM "
                                + table.replace("_aud", ""))).isNotEqualTo(List.of("0"));
                assertThat(strings(connection, "SELECT DISTINCT revtype FROM " + table)).as(table)
                        .containsExactly("0");
            }
            assertThat(strings(connection, "SELECT left(name, 13) || '|' || xp || '|' || name_mod"
                    + " FROM dcis_operative_aud")).containsExactly("SYN Operative|5|true", "SYN Operative|5|true");
            assertThat(strings(connection, "SELECT setordinal FROM dcis_briefing_participant_aud ORDER BY 1"))
                    .containsExactly("0", "1");
            assertThat(strings(connection, "SELECT role FROM torg_user_profile_role_aud")).containsExactly("handler");
            assertThat(strings(connection, "SELECT count(*) FROM torg_revision WHERE actor_profile_id IS NULL"))
                    .as("one revision for the user profiles and one for the DCIS").containsExactly("2");
            assertThat(strings(connection, "SELECT count(*) FROM history_entry WHERE revision IS NULL"))
                    .containsExactly("1");

            migrate(TORG_SECURITY, TORG_PERSISTENCE);
            assertThat(strings(connection, "SELECT count(*) FROM torg_revision")).containsExactly("2");
        }
    }

    private static void insertData(final Connection connection) throws SQLException {
        for (String profile : List.of(PROFILE, OTHER)) {
            execute(connection, "INSERT INTO torg_user_profile (id, version, created, modified, issuer, subject, user_name)"
                    + " VALUES (" + profile + ", 0, now(), now(), 'https://sso.example.test/realms/synthetic', 's' || "
                    + profile + ", 'u' || " + profile + ")");
        }
        execute(connection, "INSERT INTO torg_user_profile_role (user_profile_id, role) VALUES (" + PROFILE
                + ", 'handler')");
        String operative = ID.formatted("10");
        String second = ID.formatted("11");
        for (String member : List.of(operative, second)) {
            execute(connection, "INSERT INTO dcis_operative (id, version, created, owner_profile_id, name, faction_slug,"
                    + " cosm_slug, xp, money) VALUES (" + member + ", 0, now(), " + PROFILE + ", 'SYN Operative ' || "
                    + member + ", 'syn-alpha', 'core-earth', 5, 0)");
        }
        execute(connection, "INSERT INTO dcis_faction (id, version, created, slug, name, cosm, cosm_id) VALUES ("
                + ID.formatted("12") + ", 0, now(), 'syn-alpha', 'SYN Alpha', 'core-earth', gen_random_uuid())");
        String mission = ID.formatted("13");
        execute(connection, "INSERT INTO dcis_mission (id, version, created, name, description, start_date, period,"
                + " published, success_criteria, good_success_criteria, outstanding_success_criteria) VALUES (" + mission
                + ", 0, now(), 'SYN Mission', 'd', now(), 'P1M', true, 'a', 'b', 'c')");
        execute(connection, "INSERT INTO dcis_mission_faction VALUES (" + mission + ", 'syn-alpha')");
        String briefing = ID.formatted("14");
        execute(connection, "INSERT INTO dcis_briefing (id, version, created, mission_id, faction_slug, session_date,"
                + " location) VALUES (" + briefing + ", 0, now(), " + mission + ", 'syn-alpha', now(), 'SYN')");
        String participant = " (operative_id, status, owner_consent, commander_consent, ";
        for (String member : List.of(operative, second)) {
            execute(connection, "INSERT INTO dcis_briefing_participant" + participant + "briefing_id) VALUES (" + member
                    + ", 'TENTATIVE', true, false, " + briefing + ")");
        }
        String debrief = ID.formatted("15");
        execute(connection, "INSERT INTO dcis_debrief (id, version, created, briefing_id, success, description) VALUES ("
                + debrief + ", 0, now(), " + briefing + ", 'GOOD', 'd')");
        execute(connection, "INSERT INTO dcis_operative_debrief (debrief_id, operative_id, description, success) VALUES ("
                + debrief + ", " + operative + ", 'd', 'GOOD')");
        String report = ID.formatted("16");
        execute(connection, "INSERT INTO dcis_report (id, version, created, name, faction_slug, report_date, success)"
                + " VALUES (" + report + ", 0, now(), 'SYN Report', 'syn-alpha', now(), 'GOOD')");
        execute(connection, "INSERT INTO dcis_report_participant" + participant + "report_id) VALUES (" + operative
                + ", 'TENTATIVE', true, false, " + report + ")");
        String note = ID.formatted("17");
        execute(connection, "INSERT INTO dcis_note_to_operatives (id, version, created, name, description, publish_date,"
                + " start_date, period) VALUES (" + note + ", 0, now(), 'SYN Note', 'd', now(), now(), 'P1M')");
        execute(connection, "INSERT INTO dcis_note_to_operatives_faction VALUES (" + note + ", 'syn-alpha')");
        String point = ID.formatted("18");
        execute(connection, "INSERT INTO dcis_decision_point (id, version, created, name, short_description,"
                + " earliest_start, target) VALUES (" + point + ", 0, now(), 'SYN Point', 'd', now(), now())");
        execute(connection, "INSERT INTO dcis_decision_point_faction (decision_point_id, faction_slug) VALUES (" + point
                + ", 'syn-alpha')");
        String arbitration = ID.formatted("19");
        execute(connection, "INSERT INTO dcis_arbitration (id, version, created, name, subject_type, subject_id, claim)"
                + " VALUES (" + arbitration + ", 0, now(), 'SYN Arbitration', 'REPORT', " + report + ", 'c')");
        execute(connection, "INSERT INTO dcis_arbitration_party (arbitration_id, profile_id, role) VALUES (" + arbitration
                + ", " + PROFILE + ", 'CLAIMANT')");
        execute(connection, "INSERT INTO dcis_arbitration_block (arbitration_id, first_profile_id, second_profile_id)"
                + " VALUES (" + arbitration + ", " + PROFILE + ", " + OTHER + ")");
        execute(connection, "INSERT INTO dcis_user_profile_blacklist (user_profile_id, blocked_id) VALUES (" + PROFILE
                + ", " + OTHER + ")");
        execute(connection, "INSERT INTO dcis_user_profile_commander_faction (user_profile_id, faction_slug) VALUES ("
                + PROFILE + ", 'syn-alpha')");
        execute(connection, "INSERT INTO history_entry (id, owner_type, owner_id, type, data, created, modified) VALUES ("
                + ID.formatted("20") + ", 'OPERATIVE', " + operative + ", 'PUBLIC', 'SYN', now(), now())");
    }

    private static List<String> tables(final Connection connection) throws SQLException {
        return strings(connection, "SELECT table_name FROM information_schema.tables WHERE table_schema = '" + SCHEMA
                + "' AND table_name LIKE '%\\_aud' ORDER BY 1");
    }

    private static void migrate(final File... resources) throws Exception {
        URL[] urls = new URL[resources.length];
        for (int index = 0; index < resources.length; index++) {
            urls[index] = resources[index].getCanonicalFile().toURI().toURL();
        }
        Database database = DatabaseFactory.getInstance().findCorrectDatabaseImplementation(new JdbcConnection(connect()));
        database.setDefaultSchemaName(SCHEMA);
        database.setLiquibaseSchemaName(SCHEMA);
        try (URLClassLoader classLoader = new URLClassLoader(urls, ChangeLogMigrationIT.class.getClassLoader());
             Liquibase liquibase = new Liquibase(CHANGELOG, new ClassLoaderResourceAccessor(classLoader), database)) {
            liquibase.update("");
        }
    }

    private static Connection connect() throws SQLException {
        String url = POSTGRES.getJdbcUrl();
        return DriverManager.getConnection(url + (url.contains("?") ? "&" : "?") + "currentSchema=" + SCHEMA,
                POSTGRES.getUsername(), POSTGRES.getPassword());
    }

    private static void execute(final Connection connection, final String sql) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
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
