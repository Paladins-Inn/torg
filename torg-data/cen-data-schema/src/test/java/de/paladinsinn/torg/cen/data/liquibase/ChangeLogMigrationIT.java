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
 * The start of the change log of Core Earth News on existing data (ADR-066): without the revisions of
 * {@code torg-persistence} the audit tables wait; with them, every article gets its present state as the first revision. A
 * second run changes nothing. All data is synthetic.
 *
 * <p>The core modules are no dependencies of this module; the test reads their changelogs from the sources, like the stage
 * script of the schema image does.</p>
 */
@Testcontainers
class ChangeLogMigrationIT {
    private static final String CHANGELOG = "db/changelog/cen-schema.changelog-master.yaml";
    private static final File TORG_SECURITY = new File("../../core-root/torg-security/src/main/resources");
    private static final File TORG_PERSISTENCE = new File("../../core-root/torg-persistence/src/main/resources");
    /** The columns whose audit column does not take every value of the table (ADR-066). */
    private static final String NARROW_AUDIT_COLUMNS = "SELECT b.table_name || '.' || b.column_name FROM information_schema.columns b"
            + " JOIN information_schema.columns a ON a.table_schema = b.table_schema AND a.table_name = b.table_name || '_aud'"
            + " AND a.column_name = b.column_name WHERE b.table_schema = current_schema()"
            + " AND a.data_type <> 'text' AND (a.data_type <> b.data_type"
            + " OR coalesce(a.character_maximum_length, 0) < coalesce(b.character_maximum_length, 0)"
            + " OR coalesce(a.numeric_precision, 0) < coalesce(b.numeric_precision, 0)) ORDER BY 1";
    private static final String AUDIT_TABLES = "SELECT table_name FROM information_schema.tables WHERE table_schema = 'cen'"
            + " AND table_name LIKE 'cen%\\_aud' ORDER BY 1";

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:19-alpine");

    @Test
    void theExistingArticlesStartWithTheirPresentState() throws Exception {
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            statement.execute("CREATE SCHEMA cen");
            migrate(TORG_SECURITY);
            assertThat(strings(connection, AUDIT_TABLES)).as("without torg-persistence").isEmpty();
            statement.execute("INSERT INTO cen_source (kind, source_id, version, fingerprint, received) SELECT 'MISSION',"
                    + " gen_random_uuid(), 1, 'x', now() FROM generate_series(1, 500)");
            statement.execute("INSERT INTO cen_article (id, faction_slug, source_kind, source_id, state, created, modified)"
                    + " SELECT source_id, 'delphi-council', kind, source_id, 'DRAFT', now(), now() FROM cen_source");
            statement.execute("INSERT INTO cen_article_variant (article_id, language, title, teaser, text) SELECT id, l, 'SYN',"
                    + " 'SYN', repeat('SYN ', 2000) FROM cen_article, (VALUES ('en'), ('de')) AS languages (l)");
            statement.execute("INSERT INTO cen_article_image (article_id, image_id, position) SELECT id,"
                    + " gen_random_uuid(), 0 FROM cen_article");

            migrate(TORG_SECURITY, TORG_PERSISTENCE);

            assertThat(strings(connection, NARROW_AUDIT_COLUMNS)).isEmpty();
            assertThat(strings(connection, AUDIT_TABLES)).containsExactly("cen_article_aud", "cen_article_image_aud",
                    "cen_article_variant_aud");
            assertThat(strings(connection, "SELECT count(*) || ' ' || max(revtype) FROM cen_article_aud"
                    + " WHERE state_mod AND variants_mod AND images_mod")).containsExactly("500 0");
            assertThat(strings(connection, "SELECT count(*) || ' ' || max(revtype) FROM cen_article_variant_aud"))
                    .containsExactly("1000 0");
            assertThat(strings(connection, "SELECT count(*) || ' ' || max(revtype) FROM cen_article_image_aud"))
                    .containsExactly("500 0");

            List<String> revisions = strings(connection, "SELECT count(*)::text FROM torg_revision");
            migrate(TORG_SECURITY, TORG_PERSISTENCE);
            assertThat(strings(connection, "SELECT count(*)::text FROM torg_revision")).isEqualTo(revisions);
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
                ChangeLogMigrationIT.class.getClassLoader());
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
