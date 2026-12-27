/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.liquibase;

import liquibase.integration.spring.SpringLiquibase;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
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

/**
 * The user profile becomes the owner of an image of the Torg Codex (ADR-042, ADR-064): a user name becomes the ID of its
 * profile, the ID of a profile stays, every other value becomes {@code [deleted]}, and a second run changes nothing.
 * Without {@code torg-content} or {@code torg-security} the changeset waits.
 *
 * <p>Both are no dependencies of this module; the test reads their changelogs from the sources, like the stage script of
 * the schema image does. All data is synthetic.
 */
@Testcontainers
class ImageOwnerMigrationIT {
    private static final String CHANGELOG = "db/changelog/codex-schema.changelog-master.yaml";
    private static final String CHANGESET = "2026-12-27-001-migrate";
    private static final File TORG_SECURITY = new File("../../core-root/torg-security/src/main/resources");
    private static final File TORG_CONTENT = new File("../../core-root/torg-content/src/main/resources");
    private static final String SCHEMA = "codex";
    private static final UUID NAMED = UUID.fromString("90000000-0000-4000-8000-0000000000d1");
    private static final UUID NAMED_LIKE_AN_ID = UUID.fromString("90000000-0000-4000-8000-0000000000d2");
    private static final UUID UNKNOWN_ID = UUID.fromString("90000000-0000-4000-8000-0000000000d3");

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:19-alpine");

    @Test
    void theOwnersBecomeUserProfilesAndNoUserNameStaysBehind() throws Exception {
        try (Connection connection = connect()) {
            execute(connection, "CREATE SCHEMA IF NOT EXISTS " + SCHEMA);
            // The previous schema version: without torg-security, the changeset waits.
            migrate(TORG_CONTENT);
            assertThat(changesets(connection)).isEmpty();
            // The profiles exist before the changeset runs, as in the running system.
            execute(connection, "CREATE TABLE waiting_image AS SELECT * FROM torg_image");
            execute(connection, "DROP TABLE torg_image");
            migrate(TORG_SECURITY);
            assertThat(changesets(connection)).as("without torg_image").isEmpty();
            execute(connection, "CREATE TABLE torg_image AS SELECT * FROM waiting_image");

            profile(connection, NAMED, "syn-user");
            // A user name in the form of the ID of another profile: the ID wins, so no image changes its owner.
            profile(connection, NAMED_LIKE_AN_ID, NAMED.toString());
            List<String> before = List.of("syn-user", NAMED.toString(), "syn-unknown", "Syn-User", UNKNOWN_ID.toString(),
                    "[deleted]", NAMED_LIKE_AN_ID.toString());
            for (int index = 0; index < before.size(); index++) {
                image(connection, index, before.get(index));
            }

            migrate(TORG_SECURITY, TORG_CONTENT);

            List<String> after = List.of(NAMED.toString(), NAMED.toString(), "[deleted]", "[deleted]", "[deleted]",
                    "[deleted]", NAMED_LIKE_AN_ID.toString());
            assertThat(changesets(connection)).containsExactly(CHANGESET);
            assertThat(owners(connection)).isEqualTo(after);

            // The step of the next release repeats the statement: only a name of an older instance changes.
            image(connection, before.size(), "syn-user");
            execute(connection, "DELETE FROM databasechangelog WHERE id = '" + CHANGESET + "'");
            migrate(TORG_SECURITY, TORG_CONTENT);
            List<String> repeated = new ArrayList<>(after);
            repeated.add(NAMED.toString());
            assertThat(owners(connection)).isEqualTo(repeated);
        }
    }

    private static void profile(final Connection connection, final UUID id, final String userName) throws SQLException {
        execute(connection, "INSERT INTO torg_user_profile (id, version, created, modified, issuer, subject, user_name)"
                + " VALUES ('" + id + "', 0, now(), now(), 'https://sso.example.test/realms/synthetic', 'sub-" + id
                + "', '" + userName + "')");
    }

    private static void image(final Connection connection, final int number, final String owner) throws SQLException {
        execute(connection, "INSERT INTO torg_image (id, owner_name, content_type, size_bytes, sha256, created, data)"
                + " VALUES ('" + new UUID(0L, number) + "', '" + owner + "', 'image/png', 1, 'syn', now(), '\\x00')");
    }

    private static List<String> owners(final Connection connection) throws SQLException {
        return strings(connection, "SELECT owner_name FROM torg_image ORDER BY id");
    }

    private static List<String> changesets(final Connection connection) throws SQLException {
        return strings(connection, "SELECT id FROM databasechangelog WHERE id = '" + CHANGESET + "'");
    }

    private static void migrate(final File... resources) throws Exception {
        URL[] urls = new URL[resources.length];
        for (int index = 0; index < resources.length; index++) {
            urls[index] = resources[index].getCanonicalFile().toURI().toURL();
        }
        // Spring resolves the classpath: includes of the master, like the database updater, a Spring Boot application.
        try (URLClassLoader classLoader = new URLClassLoader(urls, ImageOwnerMigrationIT.class.getClassLoader())) {
            SpringLiquibase migration = new SpringLiquibase();
            migration.setResourceLoader(new DefaultResourceLoader(classLoader));
            migration.setDataSource(new DriverManagerDataSource(url(), POSTGRES.getUsername(), POSTGRES.getPassword()));
            migration.setChangeLog("classpath:" + CHANGELOG);
            migration.setDefaultSchema(SCHEMA);
            migration.setLiquibaseSchema(SCHEMA);
            migration.afterPropertiesSet();
        }
    }

    private static Connection connect() throws SQLException {
        return DriverManager.getConnection(url(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }

    private static String url() {
        String url = POSTGRES.getJdbcUrl();
        return url + (url.contains("?") ? "&" : "?") + "currentSchema=" + SCHEMA;
    }

    private static void execute(final Connection connection, final String sql) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    private static List<String> strings(final Connection connection, final String sql) throws SQLException {
        try (Statement statement = connection.createStatement(); ResultSet rows = statement.executeQuery(sql)) {
            List<String> result = new ArrayList<>();
            while (rows.next()) {
                result.add(rows.getString(1));
            }
            return result;
        }
    }
}
