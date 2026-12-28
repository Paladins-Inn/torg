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

/**
 * The operatives that Core Earth News stored before it knew the consent of their handlers (ADR-041, ADR-065). All data is
 * synthetic.
 */
@Testcontainers
class OperativeConsentMigrationIT {
    private static final String CHANGELOG = "db/changelog/cen-schema.changelog-master.yaml";

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:19-alpine");

    @Test
    void theOperativesOfBeforeHaveNoConsent() throws Exception {
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            statement.execute("CREATE SCHEMA IF NOT EXISTS cen");
            migrate();
            for (String[] source : new String[][] {{"OPERATIVE", "b1"}, {"OPERATIVE", "b2"}, {"MISSION", "b3"},
                {"MISSION", "b4"}}) {
                statement.execute("INSERT INTO cen_source (kind, source_id, version, name, summary, xp, fingerprint,"
                        + " received) VALUES ('" + source[0] + "', " + id(source[1]) + ", 1, 'SYN', 'SYN', 5, 'x', now())");
            }
            article(statement, "c1", "OPERATIVE", "b1", "DRAFT", false, "text");
            article(statement, "c2", "OPERATIVE", "b2", "RELEASED", true, "text");
            article(statement, "c3", "MISSION", "b3", "IN_EDIT", true, "https://dcis.example.org/operative/x");
            article(statement, "c4", "MISSION", "b4", "DRAFT", false, "text");
            statement.execute("DELETE FROM databasechangelog WHERE id = '2026-12-28-002-migrate'");
            migrate();
            assertThat(strings(connection, "SELECT kind || coalesce(name, '-') || coalesce(news_consent::text, '-')"
                    + " FROM cen_source WHERE source_id IN (" + id("b1") + "," + id("b2") + "," + id("b3") + ","
                    + id("b4") + ") ORDER BY source_id")).containsExactly("OPERATIVE-false", "OPERATIVE-false",
                            "MISSIONSYN-", "MISSIONSYN-");
            assertThat(strings(connection, "SELECT right(id::text, 2) || coalesce(notice, '-') FROM cen_article"
                    + " WHERE id::text LIKE '%0c_' ORDER BY id")).containsExactly("c2SOURCE_CONSENT_ENDED",
                            "c3SOURCE_CONSENT_ENDED", "c4-");
        }
    }

    private static String id(final String end) {
        return "'00000000-0000-4000-8000-0000000000" + end + "'";
    }

    private static void article(final Statement statement, final String id, final String kind, final String source,
                                final String state, final boolean edited, final String text) throws SQLException {
        statement.execute("INSERT INTO cen_article (id, faction_slug, source_kind, source_id, state, edited, created,"
                + " modified) VALUES (" + id(id) + ", 'delphi-council', '" + kind + "', " + id(source) + ", '" + state
                + "', " + edited + ", now(), now())");
        statement.execute("INSERT INTO cen_article_variant (article_id, language, title, teaser, text) VALUES ("
                + id(id) + ", 'en', 'SYN', 'SYN', '" + text + "')");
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
