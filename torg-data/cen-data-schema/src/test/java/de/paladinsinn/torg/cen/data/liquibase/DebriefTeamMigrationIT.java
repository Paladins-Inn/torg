/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.data.liquibase;

import liquibase.Contexts;
import liquibase.LabelExpression;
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
 * The expand step of {@code cen-data-schema} 1.0.1 on a database of the release 1.0.0 (ADR-011, ADR-065): the source
 * copies of before keep their data and get no declaration, no parent, and no team; a team row needs its source copy and
 * goes with it. All data is synthetic.
 */
@Testcontainers
class DebriefTeamMigrationIT {
    private static final String CHANGELOG = "db/changelog/cen-schema.changelog-master.yaml";
    private static final String SOURCE = "'00000000-0000-4000-8000-0000000000e1'";
    private static final String OPERATIVE = "'00000000-0000-4000-8000-0000000000e2'";

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:19-alpine");

    @Test
    void theCopiesOfRelease100KeepTheirDataAndTheTeamFollowsItsCopy() throws Exception {
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            statement.execute("CREATE SCHEMA IF NOT EXISTS cen");
            migrate("!cen-data-schema-1.0.1");
            assertThat(strings(connection, "SELECT count(*) FROM information_schema.columns WHERE table_schema = 'cen'"
                    + " AND table_name = 'cen_source' AND column_name IN ('parent_id', 'news_consent_declaration')"))
                    .containsExactly("0");
            statement.execute("INSERT INTO cen_source (kind, source_id, version, name, news_consent, fingerprint,"
                    + " received) VALUES ('OPERATIVE', " + OPERATIVE + ", 1, 'SYN', true, 'x', now())");
            statement.execute("INSERT INTO cen_source (kind, source_id, version, name, fingerprint, received) VALUES"
                    + " ('REPORT', " + SOURCE + ", 1, 'SYN Report', 'y', now())");

            migrate("");

            assertThat(strings(connection, "SELECT kind || coalesce(name, '-') || coalesce(news_consent_declaration, '-')"
                    + " || coalesce(parent_id::text, '-') FROM cen_source ORDER BY source_id"))
                    .containsExactly("REPORTSYN Report--", "OPERATIVESYN--");
            statement.execute("INSERT INTO cen_source_team (kind, source_id, operative_id, description, outcome) VALUES"
                    + " ('REPORT', " + SOURCE + ", " + OPERATIVE + ", 'SYN personal', 'GOOD')");
            assertThatThrownBy(() -> statement.execute("INSERT INTO cen_source_team (kind, source_id, operative_id)"
                    + " VALUES ('DEBRIEF', " + SOURCE + ", " + OPERATIVE + ")")).isInstanceOf(SQLException.class)
                    .hasMessageContaining("cen_source_team_source_fk");
            statement.execute("DELETE FROM cen_source WHERE kind = 'REPORT'");
            assertThat(strings(connection, "SELECT count(*) FROM cen_source_team")).containsExactly("0");
            assertThat(strings(connection, "SELECT indexname FROM pg_indexes WHERE schemaname = 'cen' AND indexname IN"
                    + " ('cen_source_parent_idx', 'cen_source_team_operative_idx') ORDER BY indexname"))
                    .containsExactly("cen_source_parent_idx", "cen_source_team_operative_idx");
        }
    }

    private static void migrate(final String labels) throws Exception {
        Database database = DatabaseFactory.getInstance()
                .findCorrectDatabaseImplementation(new JdbcConnection(connect()));
        database.setDefaultSchemaName("cen");
        database.setLiquibaseSchemaName("cen");
        try (Liquibase liquibase = new Liquibase(CHANGELOG, new ClassLoaderResourceAccessor(), database)) {
            liquibase.update(new Contexts(), new LabelExpression(labels));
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
