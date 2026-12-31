/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.data.liquibase;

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
 * The AI provenance and the authors of the articles (ADR-071): the columns of the tables and of the change log, and the
 * authors of the existing articles from the change log. Revisions without an actor and profiles without a display name name
 * nobody; each author counts once, in the order of the first revision. All data is synthetic.
 */
@Testcontainers
class ArticleAuthorsMigrationIT {
    private static final String CHANGELOG = "db/changelog/cen-schema.changelog-master.yaml";
    private static final File TORG_SECURITY = new File("../../core-root/torg-security/src/main/resources");
    private static final File TORG_PERSISTENCE = new File("../../core-root/torg-persistence/src/main/resources");
    private static final String ARTICLE = "00000000-0000-4000-8000-0000000000a1";
    private static final String OTHER = "00000000-0000-4000-8000-0000000000a2";
    private static final String FIRST = "00000000-0000-4000-8000-0000000000f1";
    private static final String SECOND = "00000000-0000-4000-8000-0000000000f2";
    private static final String NAMELESS = "00000000-0000-4000-8000-0000000000f3";

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:19-alpine");

    @Test
    void theAuthorsComeFromTheChangeLog() throws Exception {
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            statement.execute("CREATE SCHEMA cen");
            migrate(TORG_SECURITY, TORG_PERSISTENCE);
            assertThat(strings(connection, "SELECT column_name FROM information_schema.columns WHERE table_schema = 'cen'"
                    + " AND column_name LIKE 'ai\\_%' ORDER BY table_name, column_name")).containsExactly(
                    "ai_label_hidden", "ai_label_hidden", "ai_label_hidden_mod", "ai_assisted", "ai_assisted");

            statement.execute("INSERT INTO cen_source (kind, source_id, version, fingerprint, received) VALUES"
                    + " ('MISSION', '" + ARTICLE + "', 1, 'x', now()), ('MISSION', '" + OTHER + "', 1, 'x', now())");
            statement.execute("INSERT INTO cen_article (id, faction_slug, source_kind, source_id, state, created, modified)"
                    + " SELECT source_id, 'delphi-council', kind, source_id, 'DRAFT', now(), now() FROM cen_source");
            for (String[] profile : new String[][]{{FIRST, "'SYN First'"}, {SECOND, "'SYN Second'"},
                    {NAMELESS, "NULL"}}) {
                statement.execute("INSERT INTO torg_user_profile (id, version, created, modified, issuer, subject,"
                        + " user_name, name) VALUES ('" + profile[0] + "', 0, now(), now(), 'https://sso.example.org',"
                        + " '" + profile[0] + "', 'syn-" + profile[0] + "', " + profile[1] + ")");
            }
            // revisions: an event, the second editor, the nameless editor, the first editor, the second editor again
            String[] actors = {null, SECOND, NAMELESS, FIRST, SECOND};
            for (String actor : actors) {
                statement.execute("INSERT INTO torg_revision (id, created, actor_profile_id) VALUES"
                        + " (nextval('torg_revision_seq'), now(), " + (actor == null ? "NULL" : "'" + actor + "'") + ")");
                statement.execute("INSERT INTO cen_article_aud (rev, revtype, id, state, state_mod) VALUES"
                        + " (currval('torg_revision_seq'), 1, '" + ARTICLE + "', 'IN_EDIT', true)");
            }
            statement.execute("DELETE FROM databasechangelog WHERE id = '2026-12-31-005-migrate'");

            migrate(TORG_SECURITY, TORG_PERSISTENCE);

            assertThat(strings(connection, "SELECT position || ' ' || profile_id || ' ' || name FROM cen_article_author"
                    + " ORDER BY article_id, position")).containsExactly("0 " + SECOND + " SYN Second",
                    "1 " + FIRST + " SYN First");

            statement.execute("DELETE FROM databasechangelog WHERE id = '2026-12-31-005-migrate'");
            migrate(TORG_SECURITY, TORG_PERSISTENCE);
            assertThat(strings(connection, "SELECT count(*)::text FROM cen_article_author")).as("a second run")
                    .containsExactly("2");
        }
    }

    private static void migrate(final File... modules) throws Exception {
        List<URL> urls = new ArrayList<>();
        for (File module : modules) {
            urls.add(module.getCanonicalFile().toURI().toURL());
        }
        Database database = DatabaseFactory.getInstance()
                .findCorrectDatabaseImplementation(new JdbcConnection(connect()));
        database.setDefaultSchemaName("cen");
        database.setLiquibaseSchemaName("cen");
        try (URLClassLoader loader = new URLClassLoader(urls.toArray(URL[]::new),
                ArticleAuthorsMigrationIT.class.getClassLoader());
                Liquibase liquibase = new Liquibase(CHANGELOG, new ClassLoaderResourceAccessor(loader), database)) {
            liquibase.update("");
        }
    }

    private static Connection connect() throws SQLException {
        String url = POSTGRES.getJdbcUrl();
        return DriverManager.getConnection(url + (url.contains("?") ? "&" : "?") + "currentSchema=cen",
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
