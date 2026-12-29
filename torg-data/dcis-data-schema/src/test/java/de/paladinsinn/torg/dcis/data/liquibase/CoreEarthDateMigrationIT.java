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
import org.junit.jupiter.api.BeforeEach;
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
 * The Core Earth Date (CED) of existing data (ADR-062): spread over March 2018 in the order of the real dates, a briefing never
 * before its mission, a debrief on the day of its briefing, and every open decision point on the last day. Nothing else of
 * the data changes, so the assignments to the decision points stay, and the change log shows no change of the CED.
 *
 * <p>The test takes the changesets from the start of the change log out of the log of Liquibase, inserts the data, and
 * migrates again: the data then meets the changesets like the data of an installation. All data is synthetic.</p>
 */
@Testcontainers
class CoreEarthDateMigrationIT {
    private static final String CHANGELOG = "db/changelog/dcis-schema.changelog-master.yaml";
    private static final File TORG_SECURITY = new File("../../core-root/torg-security/src/main/resources");
    private static final File TORG_PERSISTENCE = new File("../../core-root/torg-persistence/src/main/resources");
    private static final String SCHEMA = "dcis";
    private static final String ID = "'92000000-0000-4000-8000-0000000000%s'";

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:19-alpine");

    /** Every value of the dated tables apart from the CED. */
    private static final List<String> UNCHANGED = List.of(
            "SELECT to_jsonb(o) - 'ced' FROM dcis_mission o ORDER BY id",
            "SELECT to_jsonb(o) - 'ced' FROM dcis_briefing o ORDER BY id",
            "SELECT to_jsonb(o) - 'ced' FROM dcis_debrief o ORDER BY id",
            "SELECT to_jsonb(o) - 'ced' FROM dcis_report o ORDER BY id",
            "SELECT to_jsonb(o) - 'ced' FROM dcis_note_to_operatives o ORDER BY id",
            "SELECT to_jsonb(o) - 'ced' FROM dcis_decision_point o ORDER BY id",
            "SELECT count(*) FROM history_entry");
    /** The assignments of all objects to the decision points, by the real dates and the common factions. */
    private static final String ASSIGNMENTS = "WITH real AS ("
            + "SELECT m.id, (m.start_date AT TIME ZONE 'UTC' + m.period::interval) AT TIME ZONE 'UTC' AS day, f.faction_slug"
            + " FROM dcis_mission m JOIN dcis_mission_faction f ON f.mission_id = m.id WHERE m.deleted IS NULL"
            + " UNION ALL SELECT n.id, (n.start_date AT TIME ZONE 'UTC' + n.period::interval) AT TIME ZONE 'UTC',"
            + " f.faction_slug FROM dcis_note_to_operatives n JOIN dcis_note_to_operatives_faction f ON f.note_id = n.id"
            + " UNION ALL SELECT id, report_date, faction_slug FROM dcis_report)"
            + " SELECT p.name || ':' || r.id FROM dcis_decision_point p"
            + " JOIN dcis_decision_point_faction f ON f.decision_point_id = p.id"
            + " JOIN real r ON r.faction_slug = f.faction_slug AND r.day BETWEEN p.earliest_start AND p.target ORDER BY 1";

    @BeforeEach
    void emptySchema() throws SQLException {
        try (Connection connection = connect()) {
            execute(connection, "DROP SCHEMA IF EXISTS " + SCHEMA + " CASCADE");
            execute(connection, "CREATE SCHEMA " + SCHEMA);
        }
    }

    @Test
    void existingDataIsSpreadOverMarch2018() throws Exception {
        migrate(TORG_SECURITY, TORG_PERSISTENCE);
        try (Connection connection = connect()) {
            insertData(connection);
            List<List<String>> before = values(connection);
            List<String> assignments = strings(connection, ASSIGNMENTS);
            assertThat(assignments).as("the data has assignments").hasSizeGreaterThan(2);
            // From the start of the change log on, Liquibase meets the data like in an existing installation.
            execute(connection, "DELETE FROM databasechangelog WHERE id IN ('2026-12-28-302-migrate',"
                    + " '2026-12-29-303-migrate', '2026-12-29-304-migrate')");

            migrate(TORG_SECURITY, TORG_PERSISTENCE);

            // Nine dated objects: places 0 to 8 of 29 days.
            assertThat(strings(connection, "SELECT name || ' ' || ced FROM dcis_mission ORDER BY start_date"))
                    .containsExactly("SYN M1 2018-03-01", "SYN deleted 2018-03-08", "SYN M2 2018-03-11", "SYN M3 2018-03-26");
            assertThat(strings(connection, "SELECT location || ' ' || ced FROM dcis_briefing ORDER BY location"))
                    .containsExactly("SYN B1 2018-03-04", "SYN B3 before its mission 2018-03-30");
            assertThat(strings(connection, "SELECT ced FROM dcis_note_to_operatives")).containsExactly("2018-03-15");
            assertThat(strings(connection, "SELECT ced FROM dcis_report")).containsExactly("2018-03-22");
            assertThat(strings(connection, "SELECT name || ' ' || ced FROM dcis_decision_point ORDER BY target"))
                    .containsExactly("SYN rated 2018-03-19", "SYN open 2018-03-31", "SYN later 2018-03-31");
            assertThat(strings(connection, "SELECT count(*) FROM dcis_debrief d JOIN dcis_briefing b ON b.id = d.briefing_id"
                    + " WHERE d.ced = b.ced")).containsExactly("2");
            assertThat(strings(connection, "SELECT count(*) FROM dcis_briefing b JOIN dcis_mission m ON m.id = b.mission_id"
                    + " WHERE b.ced < m.ced")).containsExactly("0");

            assertThat(values(connection)).as("nothing apart from the CED changes").isEqualTo(before);
            assertThat(strings(connection, ASSIGNMENTS)).isEqualTo(assignments);
        }
    }

    @Test
    void theChangeLogHoldsTheCedWithoutAChange() throws Exception {
        migrate(TORG_SECURITY, TORG_PERSISTENCE);
        try (Connection connection = connect()) {
            insertData(connection);
            execute(connection, "DELETE FROM databasechangelog WHERE id IN ('2026-12-28-302-migrate')");
            migrate(TORG_SECURITY, TORG_PERSISTENCE);
            // A user changed the first mission between the start of the change log and the new column.
            execute(connection, "INSERT INTO torg_revision (id, created) VALUES (nextval('torg_revision_seq'), now())");
            execute(connection, "INSERT INTO dcis_mission_aud (rev, revtype, id, name, name_mod) SELECT"
                    + " currval('torg_revision_seq'), 1, id, 'SYN M1 changed', true FROM dcis_mission WHERE name = 'SYN M1'");
            String revisions = "SELECT count(*) FROM torg_revision";
            List<String> before = strings(connection, revisions);
            execute(connection, "DELETE FROM databasechangelog WHERE id IN ('2026-12-29-303-migrate', '2026-12-29-304-migrate')");

            migrate(TORG_SECURITY, TORG_PERSISTENCE);

            for (String table : List.of("mission", "briefing", "debrief", "report", "note_to_operatives", "decision_point")) {
                assertThat(strings(connection, "SELECT count(*) FROM dcis_" + table + "_aud a JOIN dcis_" + table
                        + " o ON o.id = a.id WHERE a.ced IS DISTINCT FROM o.ced OR a.ced_mod IS DISTINCT FROM (a.revtype = 0)"))
                        .as(table).containsExactly("0");
                assertThat(strings(connection, "SELECT count(*) FROM dcis_" + table + "_aud")).as(table)
                        .isNotEqualTo(List.of("0"));
            }
            assertThat(strings(connection, revisions)).as("no revision").isEqualTo(before);
            assertThat(strings(connection, "SELECT count(*) FROM history_entry")).containsExactly("0");
        }
    }

    @Test
    void oneObjectGetsTheFirstDay() throws Exception {
        migrate(TORG_SECURITY, TORG_PERSISTENCE);
        try (Connection connection = connect()) {
            mission(connection, "01", "SYN only", "2026-01-01", "NULL");
            execute(connection, "DELETE FROM databasechangelog WHERE id = '2026-12-29-303-migrate'");

            migrate(TORG_SECURITY, TORG_PERSISTENCE);

            assertThat(strings(connection, "SELECT ced FROM dcis_mission")).containsExactly("2018-03-01");
        }
    }

    private static List<List<String>> values(final Connection connection) throws SQLException {
        List<List<String>> values = new ArrayList<>();
        for (String query : UNCHANGED) {
            values.add(strings(connection, query));
        }
        return values;
    }

    private static void insertData(final Connection connection) throws SQLException {
        mission(connection, "01", "SYN M1", "2026-01-01", "NULL");
        mission(connection, "02", "SYN deleted", "2026-01-20", "now()");
        mission(connection, "03", "SYN M2", "2026-02-01", "NULL");
        mission(connection, "04", "SYN M3", "2026-05-01", "NULL");
        briefing(connection, "11", "01", "SYN B1", "2026-01-15");
        briefing(connection, "12", "04", "SYN B3 before its mission", "2026-04-01");
        for (String number : List.of("1", "2")) {
            execute(connection, "INSERT INTO dcis_debrief (id, version, created, briefing_id, success, description) VALUES ("
                    + ID.formatted("2" + number) + ", 0, now(), " + ID.formatted("1" + number) + ", 'GOOD', 'd')");
        }
        execute(connection, "INSERT INTO dcis_note_to_operatives (id, version, created, name, description, publish_date,"
                + " start_date, period) VALUES (" + ID.formatted("31") + ", 0, now(), 'SYN Note', 'd', now(),"
                + " '2026-02-10Z', 'P1M')");
        execute(connection, "INSERT INTO dcis_note_to_operatives_faction VALUES (" + ID.formatted("31") + ", 'syn-alpha')");
        execute(connection, "INSERT INTO dcis_report (id, version, created, name, faction_slug, report_date, success)"
                + " VALUES (" + ID.formatted("41") + ", 0, now(), 'SYN Report', 'syn-alpha', '2026-03-05Z', 'GOOD')");
        point(connection, "51", "SYN rated", "2026-01-01", "2026-02-28", "'2026-03-01Z'");
        point(connection, "52", "SYN open", "2026-03-01", "2026-06-30", "NULL");
        point(connection, "53", "SYN later", "2026-07-01", "2026-12-31", "NULL");
    }

    private static void mission(final Connection connection, final String id, final String name, final String start,
                                final String deleted) throws SQLException {
        execute(connection, "INSERT INTO dcis_mission (id, version, created, name, description, start_date, period,"
                + " published, success_criteria, good_success_criteria, outstanding_success_criteria, deleted) VALUES ("
                + ID.formatted(id) + ", 3, now(), '" + name + "', 'd', '" + start + "Z', 'P1M', true, 'a', 'b', 'c', "
                + deleted + ")");
        execute(connection, "INSERT INTO dcis_mission_faction VALUES (" + ID.formatted(id) + ", 'syn-alpha')");
    }

    private static void briefing(final Connection connection, final String id, final String mission,
                                 final String location, final String date) throws SQLException {
        execute(connection, "INSERT INTO dcis_briefing (id, version, created, mission_id, faction_slug, session_date,"
                + " location) VALUES (" + ID.formatted(id) + ", 0, now(), " + ID.formatted(mission) + ", 'syn-alpha', '"
                + date + "Z', '" + location + "')");
    }

    private static void point(final Connection connection, final String id, final String name, final String start,
                              final String target, final String rated) throws SQLException {
        execute(connection, "INSERT INTO dcis_decision_point (id, version, created, name, short_description,"
                + " earliest_start, target, rated) VALUES (" + ID.formatted(id) + ", 0, now(), '" + name + "', 'd', '"
                + start + "Z', '" + target + "Z', " + rated + ")");
        execute(connection, "INSERT INTO dcis_decision_point_faction (decision_point_id, faction_slug) VALUES ("
                + ID.formatted(id) + ", 'syn-alpha')");
    }

    private static void migrate(final File... resources) throws Exception {
        URL[] urls = new URL[resources.length];
        for (int index = 0; index < resources.length; index++) {
            urls[index] = resources[index].getCanonicalFile().toURI().toURL();
        }
        Database database = DatabaseFactory.getInstance().findCorrectDatabaseImplementation(new JdbcConnection(connect()));
        database.setDefaultSchemaName(SCHEMA);
        database.setLiquibaseSchemaName(SCHEMA);
        try (URLClassLoader classLoader = new URLClassLoader(urls, CoreEarthDateMigrationIT.class.getClassLoader());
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
