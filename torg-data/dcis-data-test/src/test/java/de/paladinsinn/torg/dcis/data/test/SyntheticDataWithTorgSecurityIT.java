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
 * Applies the test master with the changelog of {@code torg-security} (ADR-064): the schema master moves the
 * references of the data objects to {@code torg_user_profile} before any data exists, so the copy
 * {@code 2026-12-26-001-test-data} brings the invented profiles and their roles there before the operatives, the
 * briefing, and the report that they own or command.
 *
 * <p>{@code torg-security} is not a dependency of this module; the test reads its changelog from the sources, like
 * the stage script of the schema image does.
 */
@Testcontainers
class SyntheticDataWithTorgSecurityIT {
    private static final String MASTER = "db/changelog/dcis-test.changelog-master.yaml";
    private static final File TORG_SECURITY_RESOURCES = new File("../../core-root/torg-security/src/main/resources");

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:19-alpine");

    @Test
    void theInventedProfilesBecomeSharedProfilesBeforeTheDataTheyOwn() throws Exception {
        try (Connection connection = connect()) {
            try (Statement statement = connection.createStatement()) {
                statement.execute("CREATE SCHEMA IF NOT EXISTS dcis");
            }
            migrate();

            List<String> ids = strings(connection, "SELECT id FROM databasechangelog ORDER BY orderexecuted");
            assertThat(ids).containsSubsequence("2026-12-25-500-expand", "2026-12-25-501-expand",
                    "2026-12-26-004-migrate", "dcis-data-version", "2026-12-21-003-test-data",
                    "2026-12-26-001-test-data", "2026-12-16-001-test-data", "2026-12-21-002-test-data",
                    "dcis-data-test-version");
            assertThat(strings(connection, "SELECT labels FROM databasechangelog WHERE id = '2026-12-26-001-test-data'"))
                    .containsExactly("dcis-data-test-3.0.1");

            assertThat(strings(connection, "SELECT p.user_name || '|' || p.name || '|' || p.publicly_visible"
                    + " FROM torg_user_profile p JOIN dcis_user_profile d ON d.id = p.id AND d.issuer = p.issuer"
                    + " AND d.subject = p.subject ORDER BY p.user_name")).containsExactly(
                    "test-commander|Test Commander|true", "test-player-a|Test Player A|true",
                    "test-player-b|Test Player B|false");
            assertThat(strings(connection, "SELECT p.user_name || '|' || r.role FROM torg_user_profile_role r"
                    + " JOIN torg_user_profile p ON p.id = r.user_profile_id ORDER BY p.user_name, r.role"))
                    .containsExactly("test-commander|commander", "test-commander|handler", "test-player-a|handler",
                            "test-player-b|handler");
            // the shared profiles own the operatives and command the briefing and the report (ADR-056)
            assertThat(strings(connection, "SELECT p.user_name || '|' || count(o.id) FROM torg_user_profile p"
                    + " LEFT JOIN dcis_operative o ON o.owner_profile_id = p.id GROUP BY p.user_name"
                    + " ORDER BY p.user_name")).containsExactly("test-commander|0", "test-player-a|2", "test-player-b|2");
            assertThat(strings(connection, "SELECT p.user_name FROM dcis_briefing b"
                    + " JOIN torg_user_profile p ON p.id = b.commander_profile_id")).containsExactly("test-commander");
            assertThat(strings(connection, "SELECT p.user_name FROM dcis_report r"
                    + " JOIN torg_user_profile p ON p.id = r.commander_profile_id")).containsExactly("test-commander");
            assertThat(strings(connection, "SELECT ref.relname FROM pg_constraint con"
                    + " JOIN pg_class ref ON ref.oid = con.confrelid WHERE con.conname = 'dcis_operative_owner_tprofile_fk'"))
                    .containsExactly("torg_user_profile");

            // A second run applies nothing and copies nothing twice.
            int applied = ids.size();
            migrate();
            assertThat(strings(connection, "SELECT count(*) FROM databasechangelog"))
                    .containsExactly(String.valueOf(applied));
            assertThat(strings(connection, "SELECT count(*) FROM torg_user_profile")).containsExactly("3");
        }
    }

    private static void migrate() throws Exception {
        Database database = DatabaseFactory.getInstance().findCorrectDatabaseImplementation(new JdbcConnection(connect()));
        database.setDefaultSchemaName("dcis");
        database.setLiquibaseSchemaName("dcis");
        // The test class path plus the resources of torg-security, as if torg-security were on the class path.
        ClassLoader classLoader = new URLClassLoader(new URL[]{TORG_SECURITY_RESOURCES.getCanonicalFile().toURI().toURL()},
                SyntheticDataWithTorgSecurityIT.class.getClassLoader());
        try (Liquibase liquibase = new Liquibase(MASTER, new ClassLoaderResourceAccessor(classLoader), database)) {
            liquibase.update("");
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
