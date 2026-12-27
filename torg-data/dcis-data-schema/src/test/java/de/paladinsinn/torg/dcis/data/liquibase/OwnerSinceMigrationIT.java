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
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The time since which the owner owns an existing operative (ADR-041, ADR-053): the creation for a first owner, the last
 * assignment with the default text, and the time of the migration if the time is unknown. All data is synthetic.
 */
@Testcontainers
class OwnerSinceMigrationIT {
    private static final String CHANGESET = "2026-12-27-202-migrate";
    private static final String ASSIGNED = "Assigned operative to a new owner";
    private static final String REWRITTEN = "Removed by pseudonymization";
    private static final UUID OWNER = UUID.fromString("90000000-0000-4000-8000-0000000000e1");
    private static final UUID OTHER = UUID.fromString("90000000-0000-4000-8000-0000000000e2");
    private static final UUID JUDGE = UUID.fromString("90000000-0000-4000-8000-0000000000e3");

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:19-alpine");

    @Test
    void theHistoryDecidesSinceWhenTheOwnerOwnsAnOperative() throws Exception {
        try (Connection connection = connect()) {
            execute(connection, "CREATE SCHEMA IF NOT EXISTS dcis");
            migrate();
            for (UUID profile : new UUID[] {OWNER, OTHER, JUDGE}) {
                execute(connection, "INSERT INTO dcis_user_profile (id, version, created, issuer, subject, user_name,"
                        + " name, publicly_visible) VALUES ('" + profile + "', 0, now(),"
                        + " 'https://sso.example.test/realms/synthetic', 'sub-" + profile + "', 'syn-" + profile
                        + "', 'Synthetic User', false)");
            }
            // A first owner, also with the text of an assignment that a user wrote, and with a typed first text.
            UUID first = operative(connection, 1, OWNER);
            entry(connection, first, OWNER, "Created with a text of the user", 1);
            entry(connection, first, OTHER, ASSIGNED, 5);
            UUID withoutHistory = operative(connection, 2, OWNER);
            // Assigned with the default text after the former owner left; the text of another user before counts not.
            UUID assigned = operative(connection, 3, OWNER);
            entry(connection, assigned, null, REWRITTEN, 1);
            rewritten(connection, assigned, 3);
            entry(connection, assigned, JUDGE, ASSIGNED, 6);
            UUID forged = operative(connection, 4, OWNER);
            entry(connection, forged, null, REWRITTEN, 1);
            rewritten(connection, forged, 3);
            entry(connection, forged, OTHER, ASSIGNED, 2);
            // Assigned with a typed text: the time is unknown. The same handler who gets it back is no first owner.
            UUID typed = operative(connection, 5, OWNER);
            entry(connection, typed, null, REWRITTEN, 1);
            entry(connection, typed, JUDGE, "Typed text of the judge", 6);
            UUID foreign = operative(connection, 6, OWNER);
            entry(connection, foreign, OTHER, "Created operative", 1);
            UUID back = operative(connection, 7, OWNER);
            entry(connection, back, OWNER, "Created operative", 1);
            entry(connection, back, null, "Changed owner: from " + OTHER + " to " + OWNER, 4);
            UUID ownerless = operative(connection, 8, null);
            entry(connection, ownerless, null, REWRITTEN, 1);
            UUID known = operative(connection, 9, OWNER);
            entry(connection, known, OTHER, "Created operative", 1);
            execute(connection, "UPDATE dcis_operative SET owner_since = " + day(2) + " WHERE id = '" + known + "'");

            execute(connection, "DELETE FROM databasechangelog WHERE id = '" + CHANGESET + "'");
            migrate();

            assertThat(since(connection, first)).isEqualTo("day 1");
            assertThat(since(connection, withoutHistory)).isEqualTo("day 1");
            assertThat(since(connection, assigned)).isEqualTo("day 6");
            assertThat(since(connection, forged)).as("never before the former owner left").isEqualTo("day 3");
            for (UUID unknown : new UUID[] {typed, foreign, back}) {
                assertThat(since(connection, unknown)).isEqualTo("now");
            }
            assertThat(since(connection, ownerless)).isNull();
            assertThat(since(connection, known)).as("a known time stays").isEqualTo("day 2");
        }
    }

    private static UUID operative(final Connection connection, final int number, final UUID owner) throws SQLException {
        UUID id = new UUID(0L, number);
        execute(connection, "INSERT INTO dcis_operative (id, version, created, name, owner_profile_id) VALUES ('" + id
                + "', 0, " + day(1) + ", 'Syn-" + number + "', " + quoted(owner) + ")");
        return id;
    }

    private static void entry(final Connection connection, final UUID operative, final UUID creator, final String data,
                              final int day) throws SQLException {
        execute(connection, "INSERT INTO history_entry (id, owner_type, owner_id, creator_profile_id, type, data, created,"
                + " modified) VALUES ('" + UUID.randomUUID() + "', 'OPERATIVE', '" + operative + "', " + quoted(creator)
                + ", 'PUBLIC', '" + data + "', " + day(day) + ", " + day(day) + ")");
    }

    /** The day on which the entries of the former owner were rewritten. */
    private static void rewritten(final Connection connection, final UUID operative, final int day) throws SQLException {
        execute(connection, "UPDATE history_entry SET modified = " + day(day) + " WHERE owner_id = '" + operative
                + "' AND data = '" + REWRITTEN + "'");
    }

    private static String day(final int day) {
        return "'2026-01-0" + day + "T00:00:00Z'::timestamptz";
    }

    private static String quoted(final UUID id) {
        return id == null ? "NULL" : "'" + id + "'";
    }

    private static String since(final Connection connection, final UUID operative) throws SQLException {
        try (Statement statement = connection.createStatement(); ResultSet rows = statement.executeQuery(
                "SELECT CASE WHEN owner_since > now() - interval '1 hour' THEN 'now' ELSE 'day ' || extract(day FROM"
                        + " owner_since AT TIME ZONE 'UTC') END FROM dcis_operative WHERE id = '" + operative + "'")) {
            assertThat(rows.next()).isTrue();
            return rows.getString(1);
        }
    }

    private static void migrate() throws Exception {
        Database database = DatabaseFactory.getInstance().findCorrectDatabaseImplementation(new JdbcConnection(connect()));
        database.setDefaultSchemaName("dcis");
        database.setLiquibaseSchemaName("dcis");
        try (Liquibase liquibase = new Liquibase("db/changelog/dcis-schema.changelog-master.yaml",
                new ClassLoaderResourceAccessor(), database)) {
            liquibase.update("");
        }
    }

    private static Connection connect() throws SQLException {
        String url = POSTGRES.getJdbcUrl();
        return DriverManager.getConnection(url + (url.contains("?") ? "&" : "?") + "currentSchema=dcis",
                POSTGRES.getUsername(), POSTGRES.getPassword());
    }

    private static void execute(final Connection connection, final String sql) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }
}
