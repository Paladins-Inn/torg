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

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The schema master of DCIS includes the changelog of {@code torg-security} (ADR-064): with {@code torg-security} on
 * the class path, the empty tables of the shared user profiles and API keys exist in the schema {@code dcis}, before
 * the version tag of {@code dcis-data-schema}. DCIS keeps its own profiles and API keys for now.
 *
 * <p>{@code torg-security} is not a dependency of this module; the test reads its changelog from the sources, like
 * the stage script of the schema image does.
 */
@Testcontainers
class TorgSecuritySchemaIT {
    private static final String CHANGELOG = "db/changelog/dcis-schema.changelog-master.yaml";
    private static final File TORG_SECURITY_RESOURCES = new File("../../core-root/torg-security/src/main/resources");

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:19-alpine");

    @Test
    void theSchemaMasterCreatesTheEmptyTablesOfTorgSecurity() throws Exception {
        try (Connection connection = connect()) {
            try (Statement statement = connection.createStatement()) {
                statement.execute("CREATE SCHEMA IF NOT EXISTS dcis");
            }
            migrate();

            List<String> ids = strings(connection, "SELECT id FROM databasechangelog ORDER BY orderexecuted");
            assertThat(ids).containsSubsequence("2026-12-24-603-migrate", "2026-12-25-500-expand",
                    "2026-12-25-501-expand", "dcis-data-version");
            assertThat(ids).last().isEqualTo("dcis-data-version");
            List<String> tables = strings(connection, "SELECT table_name FROM information_schema.tables"
                    + " WHERE table_schema = 'dcis' AND (table_name LIKE 'torg\\_user\\_profile%'"
                    + " OR table_name LIKE 'torg\\_api\\_key%') ORDER BY table_name");
            assertThat(tables).containsExactly("torg_api_key", "torg_api_key_role", "torg_user_profile",
                    "torg_user_profile_attribute", "torg_user_profile_history", "torg_user_profile_link_code",
                    "torg_user_profile_role");
            for (String table : tables) {
                assertThat(strings(connection, "SELECT count(*) FROM dcis." + table)).as(table).containsExactly("0");
            }
            assertThat(strings(connection, "SELECT count(*) FROM information_schema.tables"
                    + " WHERE table_schema = 'public'")).containsExactly("0");

            // A second run applies nothing.
            int applied = ids.size();
            migrate();
            assertThat(strings(connection, "SELECT id FROM databasechangelog")).hasSize(applied);
        }
    }

    private static void migrate() throws Exception {
        Database database = DatabaseFactory.getInstance().findCorrectDatabaseImplementation(new JdbcConnection(connect()));
        database.setDefaultSchemaName("dcis");
        database.setLiquibaseSchemaName("dcis");
        // The test class path plus the resources of torg-security, as if torg-security were on the class path.
        ClassLoader classLoader = new URLClassLoader(new URL[]{TORG_SECURITY_RESOURCES.getCanonicalFile().toURI().toURL()},
                TorgSecuritySchemaIT.class.getClassLoader());
        try (Liquibase liquibase = new Liquibase(CHANGELOG, new ClassLoaderResourceAccessor(classLoader), database)) {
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
