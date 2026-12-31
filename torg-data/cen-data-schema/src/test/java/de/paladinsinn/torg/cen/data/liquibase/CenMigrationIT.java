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

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Applies the schema master to an empty schema {@code cen} (ADR-047, ADR-065): the tables of the source objects and
 * the articles with their keys, a second run applies nothing, nothing lands in {@code public}, and a source object has
 * at most one article per faction.
 */
@Testcontainers
class CenMigrationIT {
    private static final String CHANGELOG = "db/changelog/cen-schema.changelog-master.yaml";

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:19-alpine");

    @Test
    void theSchemaMasterCreatesTheTablesOfCenAndASecondRunAppliesNothing() throws Exception {
        try (Connection connection = connect()) {
            try (Statement statement = connection.createStatement()) {
                statement.execute("CREATE SCHEMA IF NOT EXISTS cen");
            }
            migrate();
            int applied = count(connection, "SELECT count(*) FROM databasechangelog");

            // torg-content and torg-security are not on the test classpath, so only the changesets of CEN run
            assertThat(strings(connection, "SELECT id FROM databasechangelog ORDER BY orderexecuted"))
                    .containsExactly("2026-12-27-001-expand", "2026-12-27-002-expand", "2026-12-27-003-expand",
                            "2026-12-28-001-expand", "2026-12-28-002-migrate", "2026-12-28-003-expand",
                            "2026-12-29-001-expand", "2026-12-29-002-migrate", "2026-12-31-001-expand",
                            "2026-12-31-002-expand", "2026-12-31-003-expand", "cen-data-schema-version");
            assertThat(strings(connection, "SELECT table_name FROM information_schema.tables"
                    + " WHERE table_schema = 'cen' AND table_name LIKE 'cen_%' ORDER BY table_name"))
                    .containsExactly("cen_article", "cen_article_author", "cen_article_image", "cen_article_variant", "cen_campaign", "cen_source",
                            "cen_source_faction", "cen_source_team");
            assertThat(count(connection, "SELECT count(*) FROM information_schema.tables WHERE table_schema = 'public'"))
                    .isZero();
            assertThat(columns(connection, "cen_article")).containsExactly("id", "version", "faction_slug",
                    "source_kind", "source_id", "state", "edited", "notice", "created", "modified", "released",
                    "withdrawn", "title_image_id", "linked_operatives", "ai_label_hidden");
            assertThat(columns(connection, "cen_article_variant")).containsExactly("article_id", "language", "title",
                    "teaser", "text", "title_image_alt", "ai_assisted");
            assertThat(strings(connection, "SELECT tag FROM databasechangelog WHERE tag IS NOT NULL"))
                    .singleElement().asString().startsWith("cen-data-schema-");

            try (Statement statement = connection.createStatement()) {
                statement.execute("INSERT INTO cen_source (kind, source_id, version, fingerprint, received) VALUES"
                        + " ('MISSION', '00000000-0000-4000-8000-000000000001', 1, 'x', now())");
                statement.execute("INSERT INTO cen_article (id, faction_slug, source_kind, source_id, state, created,"
                        + " modified) VALUES ('00000000-0000-4000-8000-0000000000a1', 'delphi-council', 'MISSION',"
                        + " '00000000-0000-4000-8000-000000000001', 'DRAFT', now(), now())");
                assertThatThrownBy(() -> statement.execute("INSERT INTO cen_article (id, faction_slug, source_kind,"
                        + " source_id, state, created, modified) VALUES ('00000000-0000-4000-8000-0000000000a2',"
                        + " 'delphi-council', 'MISSION', '00000000-0000-4000-8000-000000000001', 'DRAFT', now(),"
                        + " now())")).isInstanceOf(SQLException.class)
                        .hasMessageContaining("cen_article_source_faction_uk");
            }

            migrate();
            assertThat(count(connection, "SELECT count(*) FROM databasechangelog")).isEqualTo(applied);
        }
    }

    private static void migrate() throws Exception {
        Database database = DatabaseFactory.getInstance()
                .findCorrectDatabaseImplementation(new JdbcConnection(connect()));
        database.setDefaultSchemaName("cen");
        database.setLiquibaseSchemaName("cen");
        try (Liquibase liquibase = new Liquibase(CHANGELOG, new ClassLoaderResourceAccessor(), database)) {
            liquibase.update("");
        }
    }

    private static Connection connect() throws SQLException {
        String url = POSTGRES.getJdbcUrl();
        return DriverManager.getConnection(url + (url.contains("?") ? "&" : "?") + "currentSchema=cen",
                POSTGRES.getUsername(), POSTGRES.getPassword());
    }

    private static List<String> columns(final Connection connection, final String table) throws SQLException {
        return strings(connection, "SELECT column_name FROM information_schema.columns WHERE table_schema = 'cen'"
                + " AND table_name = '" + table + "' ORDER BY ordinal_position");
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
