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
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The switch of the DCIS to the shared user profiles and API keys of {@code torg-security} (ADR-064): a database of
 * the previous schema version with synthetic DCIS profiles, roles, API keys, history entries, and data objects gets
 * the schema master with the changelog of {@code torg-security}. The profiles keep their ids, the roles become lower
 * case, the API keys with a keyed digest follow with a computed expiry, the keys of the first version stay behind, the
 * references of the data objects move to {@code torg_user_profile}, and the history entries of the profiles follow
 * with their visibility. The copy skips rows that exist already, and a second run applies nothing.
 *
 * <p>{@code torg-security} is not a dependency of this module; the test reads its changelog from the sources, like
 * the stage script of the schema image does.
 */
@Testcontainers
class TorgSecurityMigrationIT {
    private static final String CHANGELOG = "db/changelog/dcis-schema.changelog-master.yaml";
    private static final File TORG_SECURITY_RESOURCES = new File("../../core-root/torg-security/src/main/resources");
    private static final String SCHEMA = "dcis";
    private static final String ISSUER = "https://sso.example.test/realms/synthetic";
    private static final List<String> MOVE = List.of("2026-12-26-001-migrate", "2026-12-26-002-migrate",
            "2026-12-26-003-migrate", "2026-12-26-004-migrate");
    private static final String HISTORY = "2026-12-26-005-migrate";

    private static final UUID ACTIVE = UUID.fromString("90000000-0000-4000-8000-0000000000c1");
    private static final UUID CLOSED = UUID.fromString("90000000-0000-4000-8000-0000000000c2");
    private static final UUID JUDGE = UUID.fromString("90000000-0000-4000-8000-0000000000c3");
    private static final UUID COPIED_BEFORE = UUID.fromString("90000000-0000-4000-8000-0000000000c4");
    private static final UUID KEY_WITH_EXPIRY = UUID.fromString("91000000-0000-4000-8000-000000000001");
    private static final UUID PRIVILEGED_KEY = UUID.fromString("91000000-0000-4000-8000-000000000002");
    private static final UUID PLAIN_KEY = UUID.fromString("91000000-0000-4000-8000-000000000003");
    private static final UUID FIRST_VERSION_KEY = UUID.fromString("91000000-0000-4000-8000-000000000004");
    private static final UUID PUBLIC_ENTRY = UUID.fromString("92000000-0000-4000-8000-000000000001");
    private static final UUID PRIVATE_ENTRY = UUID.fromString("92000000-0000-4000-8000-000000000002");
    private static final UUID SECRET_ENTRY = UUID.fromString("92000000-0000-4000-8000-000000000003");
    private static final UUID DELETED_ENTRY = UUID.fromString("92000000-0000-4000-8000-000000000004");
    private static final UUID OPERATIVE_ENTRY = UUID.fromString("92000000-0000-4000-8000-000000000005");

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:19-alpine");

    @Test
    void theDcisProfilesKeysAndHistoryMoveIntoTorgSecurity() throws Exception {
        try (Connection connection = connect()) {
            execute(connection, "CREATE SCHEMA IF NOT EXISTS " + SCHEMA);

            // The previous schema version: torg-security is absent, so the changesets of the switch wait.
            migrate(TorgSecurityMigrationIT.class.getClassLoader(), 0);
            assertThat(ids(connection)).doesNotContainAnyElementsOf(MOVE).doesNotContain(HISTORY);
            insertDcisData(connection);

            // The tables of torg-security first (2026-12-25-500-expand and -501-expand), so a profile, a role, and a
            // history entry can exist before the copy: the copy skips them instead of failing.
            migrate(withTorgSecurity(), 2);
            assertThat(ids(connection)).endsWith("2026-12-25-500-expand", "2026-12-25-501-expand");
            execute(connection, "INSERT INTO torg_user_profile (id, version, created, modified, issuer, subject,"
                    + " user_name, name) VALUES ('" + COPIED_BEFORE + "', 7, now(), now(), '" + ISSUER
                    + "', 'subject-c4', 'syn-copied-before', 'Copied Before')");
            execute(connection, "INSERT INTO torg_user_profile_role VALUES ('" + COPIED_BEFORE + "', 'handler')");

            // The update with torg-security.
            migrate(withTorgSecurity(), 0);
            List<String> ids = ids(connection);
            assertThat(ids).containsSubsequence("2026-12-24-603-migrate", "2026-12-25-500-expand",
                    "2026-12-25-501-expand", "2026-12-26-001-migrate", "2026-12-26-002-migrate",
                    "2026-12-26-003-migrate", "2026-12-26-004-migrate");
            assertThat(strings(connection, "SELECT labels FROM databasechangelog WHERE id LIKE '2026-12-26-00%'"))
                    .isNotEmpty().containsOnly("dcis-data-schema-3.0.1");
            assertProfiles(connection);
            assertRoles(connection);
            assertApiKeys(connection);
            assertForeignKeys(connection);

            // The history waits for the column visibility of torg-security; the test adds it where torg-security
            // does not have it yet.
            if (!ids.contains(HISTORY)) {
                assertThat(count(connection, "SELECT count(*) FROM information_schema.columns WHERE table_schema = '"
                        + SCHEMA + "' AND table_name = 'torg_user_profile_history' AND column_name = 'visibility'"))
                        .isZero();
                execute(connection, "ALTER TABLE torg_user_profile_history ADD COLUMN visibility varchar(16)");
                migrate(withTorgSecurity(), 0);
            }
            assertThat(ids(connection)).containsSubsequence("2026-12-26-004-migrate", HISTORY);
            assertHistory(connection);

            // A second run applies nothing.
            int applied = ids(connection).size();
            migrate(withTorgSecurity(), 0);
            assertThat(ids(connection)).hasSize(applied);
            assertThat(count(connection, "SELECT count(*) FROM torg_user_profile")).isEqualTo(4);
            assertThat(count(connection, "SELECT count(*) FROM torg_api_key")).isEqualTo(3);
        }
    }

    private static void insertDcisData(final Connection connection) throws SQLException {
        execute(connection, "INSERT INTO dcis_user_profile (id, version, created, modified, deleted, issuer, subject,"
                + " user_name, name, email, discord_id, publicly_visible, roles_verified, time_zone) VALUES"
                + " ('" + ACTIVE + "', 3, '2026-12-01T10:00:00Z', NULL, NULL, '" + ISSUER + "', 'subject-c1',"
                + " 'syn-active', 'Synthetic Active', 'v1:local:c3ludGhldGlj', NULL, true, '2026-12-20T10:00:00Z',"
                + " 'Europe/Berlin'),"
                + " ('" + CLOSED + "', 1, '2026-01-01T10:00:00Z', '2026-01-02T03:04:05Z', '2026-01-02T03:04:05Z', '"
                + ISSUER + "', 'subject-c2', 'syn-closed', 'Synthetic Closed', NULL, 'v1:local:ZGlzY29yZA==', false,"
                + " NULL, 'UTC'),"
                + " ('" + JUDGE + "', 0, '2026-12-02T10:00:00Z', '2026-12-03T10:00:00Z', NULL, '" + ISSUER
                + "', 'subject-c3', 'syn-judge', 'Synthetic Judge', NULL, NULL, true, NULL, 'UTC'),"
                + " ('" + COPIED_BEFORE + "', 0, '2026-12-04T10:00:00Z', NULL, NULL, '" + ISSUER
                + "', 'subject-c4', 'syn-copied-before', 'Synthetic Copied Before', NULL, NULL, false, NULL, 'UTC')");
        execute(connection, "INSERT INTO dcis_user_profile_role (user_profile_id, role) VALUES"
                + " ('" + ACTIVE + "', 'HANDLER'), ('" + ACTIVE + "', 'COMMANDER'), ('" + CLOSED + "', 'JUDGE'),"
                + " ('" + JUDGE + "', 'JUDGE'), ('" + JUDGE + "', 'ADMIN'), ('" + COPIED_BEFORE + "', 'HANDLER'),"
                + " ('" + COPIED_BEFORE + "', 'COMMANDER')");
        execute(connection, "INSERT INTO dcis_api_key (id, version, created, modified, owner_profile_id, prefix,"
                + " secret_hash, description, expires, last_used, rate_limit, digest_key_id) VALUES"
                + " ('" + KEY_WITH_EXPIRY + "', 2, '2026-12-24T10:00:00Z', '2026-12-25T10:00:00Z', '" + ACTIVE
                + "', 'dcis_0000000a', '" + "a".repeat(64) + "', 'Synthetic script', '2027-06-01T00:00:00Z',"
                + " '2026-12-25T11:00:00Z', 30, 'local'),"
                + " ('" + PRIVILEGED_KEY + "', 0, '2026-12-24T10:00:00Z', NULL, '" + JUDGE + "', 'dcis_0000000b', '"
                + "b".repeat(64) + "', 'Synthetic judge tool', NULL, NULL, -1, 'local'),"
                + " ('" + PLAIN_KEY + "', 0, '2026-12-24T10:00:00Z', NULL, '" + ACTIVE + "', 'dcis_0000000c', '"
                + "c".repeat(64) + "', 'Synthetic bot', NULL, NULL, -1, 'local'),"
                + " ('" + FIRST_VERSION_KEY + "', 0, '2026-12-24T09:00:00Z', NULL, '" + ACTIVE
                + "', 'dcis_0000000d', '" + "d".repeat(64) + "', 'Synthetic first version', NULL, NULL, -1, NULL)");
        execute(connection, "INSERT INTO dcis_api_key_role (api_key_id, role) VALUES"
                + " ('" + KEY_WITH_EXPIRY + "', 'HANDLER'), ('" + PRIVILEGED_KEY + "', 'JUDGE'),"
                + " ('" + PRIVILEGED_KEY + "', 'HANDLER'), ('" + PLAIN_KEY + "', 'HANDLER'),"
                + " ('" + PLAIN_KEY + "', 'COMMANDER'), ('" + FIRST_VERSION_KEY + "', 'HANDLER')");
        execute(connection, "INSERT INTO history_entry (id, owner_type, owner_id, creator_profile_id, type, data,"
                + " created, modified, deleted) VALUES"
                + " ('" + PUBLIC_ENTRY + "', 'USER_PROFILE', '" + ACTIVE + "', '" + ACTIVE
                + "', 'PUBLIC', 'Synthetic public entry', '2026-12-05T10:00:00Z', '2026-12-05T10:00:00Z', NULL),"
                + " ('" + PRIVATE_ENTRY + "', 'USER_PROFILE', '" + ACTIVE + "', '" + JUDGE
                + "', 'PRIVATE', 'Synthetic manual entry', '2026-12-06T10:00:00Z', '2026-12-06T10:00:00Z', NULL),"
                + " ('" + SECRET_ENTRY + "', 'USER_PROFILE', '" + CLOSED
                + "', NULL, 'SECRET', 'Synthetic secret entry', '2026-12-07T10:00:00Z', '2026-12-07T10:00:00Z', NULL),"
                + " ('" + DELETED_ENTRY + "', 'USER_PROFILE', '" + ACTIVE + "', '" + ACTIVE
                + "', 'PUBLIC', 'Synthetic deleted entry', '2026-12-08T10:00:00Z', '2026-12-08T10:00:00Z',"
                + " '2026-12-09T10:00:00Z'),"
                + " ('" + OPERATIVE_ENTRY + "', 'OPERATIVE', '" + UUID.randomUUID() + "', '" + ACTIVE
                + "', 'PUBLIC', 'Synthetic operative entry', '2026-12-08T10:00:00Z', '2026-12-08T10:00:00Z', NULL)");
        execute(connection, "INSERT INTO dcis_operative (id, version, created, owner_profile_id, name) VALUES ('"
                + UUID.randomUUID() + "', 0, now(), '" + ACTIVE + "', 'Synthetic Operative')");
        execute(connection, "INSERT INTO dcis_user_profile_blacklist (user_profile_id, blocked_id) VALUES ('"
                + ACTIVE + "', '" + JUDGE + "')");
        execute(connection, "INSERT INTO dcis_user_profile_commander_faction (user_profile_id, faction_slug) VALUES ('"
                + ACTIVE + "', 'synthetic-faction')");
    }

    private static void assertProfiles(final Connection connection) throws SQLException {
        assertThat(count(connection, "SELECT count(*) FROM torg_user_profile")).isEqualTo(4);
        assertThat(strings(connection, "SELECT user_name || '|' || name || '|' || version || '|' || time_zone || '|'"
                + " || publicly_visible || '|' || coalesce(email, '-') || '|' || coalesce(discord_id, '-') || '|'"
                + " || (discord_id_digest IS NULL) || '|' || retention_hold || '|' || (locked IS NULL)"
                + " FROM torg_user_profile ORDER BY user_name")).containsExactly(
                "syn-active|Synthetic Active|3|Europe/Berlin|true|v1:local:c3ludGhldGlj|-|true|false|true",
                "syn-closed|Synthetic Closed|1|UTC|false|-|v1:local:ZGlzY29yZA==|true|false|true",
                // the profile that existed before the copy stays unchanged
                "syn-copied-before|Copied Before|7|UTC|false|-|-|true|false|true",
                "syn-judge|Synthetic Judge|0|UTC|true|-|-|true|false|true");
        // ids, identity, and times: modified falls back to created; deleted becomes closed_at, purge after 3 years
        assertThat(strings(connection, "SELECT t.user_name || '|' || (t.issuer = p.issuer AND t.subject = p.subject)"
                + " || '|' || (t.created = p.created) || '|' || (t.modified = coalesce(p.modified, p.created))"
                + " || '|' || coalesce(t.roles_verified::text, '-') || '|' || coalesce(t.closed_at::text, '-')"
                + " || '|' || coalesce(t.purge_after::text, '-')"
                + " FROM torg_user_profile t JOIN dcis_user_profile p ON p.id = t.id"
                + " WHERE t.id <> '" + COPIED_BEFORE + "' ORDER BY t.user_name")).containsExactly(
                "syn-active|true|true|true|2026-12-20 10:00:00+00|-|-",
                "syn-closed|true|true|true|-|2026-01-02 03:04:05+00|2029-01-02 03:04:05+00",
                "syn-judge|true|true|true|-|-|-");
        // the old tables stay until a later contract step
        assertThat(count(connection, "SELECT count(*) FROM dcis_user_profile")).isEqualTo(4);
        assertThat(count(connection, "SELECT count(*) FROM dcis_api_key")).isEqualTo(4);
    }

    private static void assertRoles(final Connection connection) throws SQLException {
        assertThat(strings(connection, "SELECT p.user_name || '|' || r.role FROM torg_user_profile_role r"
                + " JOIN torg_user_profile p ON p.id = r.user_profile_id ORDER BY p.user_name, r.role"))
                .containsExactly("syn-active|commander", "syn-active|handler", "syn-closed|judge",
                        "syn-copied-before|commander", "syn-copied-before|handler", "syn-judge|admin",
                        "syn-judge|judge");
    }

    private static void assertApiKeys(final Connection connection) throws SQLException {
        // the key of the first version (no keyed digest) stays behind
        assertThat(strings(connection, "SELECT k.prefix || '|' || p.user_name || '|' || k.version || '|'"
                + " || (k.secret_hash = d.secret_hash) || '|' || k.digest_key_id || '|' || k.description || '|'"
                + " || k.rate_limit || '|' || coalesce(k.last_used::text, '-') || '|' || (k.created = d.created)"
                + " || '|' || (k.modified = coalesce(d.modified, d.created)) || '|' || k.expires"
                + " FROM torg_api_key k JOIN dcis_api_key d ON d.id = k.id JOIN torg_user_profile p"
                + " ON p.id = k.owner_profile_id ORDER BY k.prefix")).containsExactly(
                // an expiry stays
                "dcis_0000000a|syn-active|2|true|local|Synthetic script|30|2026-12-25 11:00:00+00|true|true"
                        + "|2027-06-01 00:00:00+00",
                // without expiry: creation plus three months for a key with JUDGE, ADMIN, or ORGA
                "dcis_0000000b|syn-judge|0|true|local|Synthetic judge tool|-1|-|true|true|2027-03-24 10:00:00+00",
                // otherwise creation plus two years
                "dcis_0000000c|syn-active|0|true|local|Synthetic bot|-1|-|true|true|2028-12-24 10:00:00+00");
        assertThat(count(connection, "SELECT count(*) FROM torg_api_key WHERE id = '" + FIRST_VERSION_KEY + "'"))
                .isZero();
        assertThat(strings(connection, "SELECT k.prefix || '|' || r.role FROM torg_api_key_role r"
                + " JOIN torg_api_key k ON k.id = r.api_key_id ORDER BY k.prefix, r.role")).containsExactly(
                "dcis_0000000a|handler", "dcis_0000000b|handler", "dcis_0000000b|judge", "dcis_0000000c|commander",
                "dcis_0000000c|handler");
    }

    private static void assertForeignKeys(final Connection connection) throws SQLException {
        String foreignKeys = "SELECT con.conname || '|' || con.confdeltype::text FROM pg_constraint con"
                + " JOIN pg_class rel ON rel.oid = con.conrelid JOIN pg_class ref ON ref.oid = con.confrelid"
                + " JOIN pg_namespace ns ON ns.oid = rel.relnamespace WHERE con.contype = 'f' AND ns.nspname = '"
                + SCHEMA + "' AND rel.relname NOT LIKE 'torg\\_%' AND ref.relname = ";
        // the 15 references of the data objects point to the shared profiles; ON DELETE stays (a = none, c = cascade)
        assertThat(strings(connection, foreignKeys + "'torg_user_profile' ORDER BY con.conname")).containsExactly(
                "dcis_arbitration_block_added_by_tprofile_fk|a", "dcis_arbitration_block_first_tprofile_fk|a",
                "dcis_arbitration_block_second_tprofile_fk|a", "dcis_arbitration_judge_tprofile_fk|a",
                "dcis_arbitration_party_tprofile_fk|a", "dcis_arbitration_started_by_tprofile_fk|a",
                "dcis_arbitration_subject_first_tprofile_fk|a", "dcis_arbitration_subject_second_tprofile_fk|a",
                "dcis_briefing_blocked_handler_blocked_by_fk|a", "dcis_briefing_blocked_handler_handler_fk|a",
                "dcis_briefing_commander_tprofile_fk|a", "dcis_operative_owner_tprofile_fk|a",
                "dcis_report_commander_tprofile_fk|a", "dcis_user_profile_blacklist_blocked_tprofile_fk|c",
                "dcis_user_profile_blacklist_tprofile_fk|c", "dcis_user_profile_commander_faction_tprofile_fk|c",
                "history_entry_creator_tprofile_fk|a");
        // only the retired roles and API keys of the DCIS keep their references to the old table
        assertThat(strings(connection, foreignKeys + "'dcis_user_profile' ORDER BY con.conname"))
                .containsExactly("dcis_api_key_owner_fk|c", "dcis_user_profile_role_profile_fk|c");

        // a profile that exists only in torg_user_profile owns an operative, blocks, and commands
        UUID newProfile = UUID.randomUUID();
        execute(connection, "INSERT INTO torg_user_profile (id, version, created, modified, issuer, subject,"
                + " user_name) VALUES ('" + newProfile + "', 0, now(), now(), '" + ISSUER + "', 'subject-new',"
                + " 'syn-new')");
        execute(connection, "INSERT INTO dcis_operative (id, version, created, owner_profile_id, name) VALUES ('"
                + UUID.randomUUID() + "', 0, now(), '" + newProfile + "', 'Synthetic New Operative')");
        execute(connection, "INSERT INTO dcis_user_profile_blacklist (user_profile_id, blocked_id) VALUES ('"
                + newProfile + "', '" + ACTIVE + "')");
        execute(connection, "INSERT INTO dcis_user_profile_commander_faction (user_profile_id, faction_slug) VALUES ('"
                + newProfile + "', 'synthetic-faction')");
        assertThat(count(connection, "SELECT count(*) FROM dcis_operative WHERE owner_profile_id = '" + newProfile
                + "'")).isEqualTo(1);
        // a profile that exists only in the old table owns nothing any more
        UUID oldOnly = UUID.randomUUID();
        execute(connection, "INSERT INTO dcis_user_profile (id, version, created, issuer, subject, user_name, name)"
                + " VALUES ('" + oldOnly + "', 0, now(), '" + ISSUER + "', 'subject-old', 'syn-old', 'Old')");
        assertThatThrownBy(() -> execute(connection, "INSERT INTO dcis_operative (id, version, created,"
                + " owner_profile_id, name) VALUES ('" + UUID.randomUUID() + "', 0, now(), '" + oldOnly
                + "', 'Synthetic Old Operative')"))
                .isInstanceOf(SQLException.class).hasMessageContaining("dcis_operative_owner_tprofile_fk");
        // the blacklist and the commander factions go with the shared profile
        execute(connection, "DELETE FROM dcis_operative WHERE owner_profile_id = '" + newProfile + "'");
        execute(connection, "DELETE FROM torg_user_profile WHERE id = '" + newProfile + "'");
        assertThat(count(connection, "SELECT count(*) FROM dcis_user_profile_blacklist WHERE user_profile_id = '"
                + newProfile + "'")).isZero();
        assertThat(count(connection, "SELECT count(*) FROM dcis_user_profile_commander_faction"
                + " WHERE user_profile_id = '" + newProfile + "'")).isZero();
        execute(connection, "DELETE FROM dcis_user_profile WHERE id = '" + oldOnly + "'");
    }

    private static void assertHistory(final Connection connection) throws SQLException {
        // the entries of the profiles with their visibility; deleted entries and entries of other objects stay
        assertThat(strings(connection, "SELECT h.id || '|' || p.user_name || '|' || coalesce(c.user_name, '-') || '|'"
                + " || h.type || '|' || h.visibility || '|' || h.data || '|' || h.created"
                + " FROM torg_user_profile_history h JOIN torg_user_profile p ON p.id = h.user_profile_id"
                + " LEFT JOIN torg_user_profile c ON c.id = h.creator_profile_id ORDER BY h.created")).containsExactly(
                PUBLIC_ENTRY + "|syn-active|syn-active|NOTE|PUBLIC|Synthetic public entry|2026-12-05 10:00:00+00",
                PRIVATE_ENTRY + "|syn-active|syn-judge|NOTE|PRIVATE|Synthetic manual entry"
                        + "|2026-12-06 10:00:00+00",
                SECRET_ENTRY + "|syn-closed|-|NOTE|SECRET|Synthetic secret entry|2026-12-07 10:00:00+00");
        // history_entry keeps all its rows until a later contract step
        assertThat(count(connection, "SELECT count(*) FROM history_entry")).isEqualTo(5);
    }

    /**
     * Applies the schema master with the given class loader.
     *
     * @param classLoader the class loader of the changelogs.
     * @param changesets  the number of changesets to apply; {@code 0} for all.
     */
    private static void migrate(final ClassLoader classLoader, final int changesets) throws Exception {
        Database database = DatabaseFactory.getInstance().findCorrectDatabaseImplementation(new JdbcConnection(connect()));
        database.setDefaultSchemaName(SCHEMA);
        database.setLiquibaseSchemaName(SCHEMA);
        try (Liquibase liquibase = new Liquibase(CHANGELOG, new ClassLoaderResourceAccessor(classLoader), database)) {
            if (changesets > 0) {
                liquibase.update(changesets, "");
            } else {
                liquibase.update("");
            }
        }
    }

    /** The test class path plus the resources of torg-security, as if torg-security were on the class path. */
    private static ClassLoader withTorgSecurity() throws Exception {
        return new URLClassLoader(new URL[]{TORG_SECURITY_RESOURCES.getCanonicalFile().toURI().toURL()},
                TorgSecurityMigrationIT.class.getClassLoader());
    }

    private static Connection connect() throws SQLException {
        String url = POSTGRES.getJdbcUrl();
        Connection connection = DriverManager.getConnection(url + (url.contains("?") ? "&" : "?") + "currentSchema="
                + SCHEMA, POSTGRES.getUsername(), POSTGRES.getPassword());
        try (Statement statement = connection.createStatement()) {
            statement.execute("SET TIME ZONE 'UTC'");
        }
        return connection;
    }

    private static void execute(final Connection connection, final String sql) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    private static List<String> ids(final Connection connection) throws SQLException {
        return strings(connection, "SELECT id FROM databasechangelog ORDER BY orderexecuted");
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
