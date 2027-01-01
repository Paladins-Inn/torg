/*
 * Copyright (c) 2027 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.open;

import liquibase.Liquibase;
import liquibase.database.Database;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The graphics of the legal texts of the DCIS (ADR-054): the open data loads them as images of the shared image
 * function, and every {@code image:<uuid>} of the privacy policy names one of them.
 *
 * <p>{@code torg-content} is no dependency of this module; the test reads its changelogs from the sources, like the
 * stage script of the schema image does.
 */
@Testcontainers
class LegalGraphicsIT {
    private static final String MASTER = "db/changelog/dcis-open.changelog-master.yaml";
    private static final File TORG_CONTENT = new File("../../core-root/torg-content/src/main/resources");
    private static final Path ARTICLES = Path.of("../../dcis-root/dcis/src/main/resources/articles");
    private static final Pattern REFERENCE = Pattern.compile("\\(image:([0-9a-f-]{36})\\)");

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:19-alpine");

    @BeforeAll
    static void appliesTheMasterTwice() throws Exception {
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            statement.execute("CREATE SCHEMA IF NOT EXISTS dcis");
        }
        update();
        update();
    }

    @Test
    void everyPictureIsAPngThatMatchesItsRow() throws Exception {
        try (Connection connection = connect(); Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery(
                     "SELECT owner_name, content_type, size_bytes, sha256, width, height, data FROM torg_image")) {
            int pictures = 0;
            while (rows.next()) {
                pictures++;
                byte[] data = rows.getBytes("data");
                ByteBuffer header = ByteBuffer.wrap(data);
                assertThat(data).startsWith(0x89, 'P', 'N', 'G').hasSizeLessThan(1_048_576);
                assertThat(rows.getString("owner_name")).isEqualTo("[system]");
                assertThat(rows.getString("content_type")).isEqualTo("image/png");
                assertThat(rows.getLong("size_bytes")).isEqualTo(data.length);
                assertThat(rows.getString("sha256"))
                        .isEqualTo(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data)));
                assertThat(rows.getInt("width")).isEqualTo(header.getInt(16));
                assertThat(rows.getInt("height")).isEqualTo(header.getInt(20));
            }
            assertThat(pictures).isEqualTo(4);
        }
    }

    @ParameterizedTest
    @CsvSource({"data-protection.md", "data-protection.de.md"})
    void thePrivacyPolicyShowsOnlyLoadedPictures(final String article) throws Exception {
        String text = Files.readString(ARTICLES.resolve(article), StandardCharsets.UTF_8);

        assertThat(REFERENCE.matcher(text).results().map(match -> match.group(1)).toList())
                .hasSize(2).doesNotHaveDuplicates().isSubsetOf(ids());
    }

    private static List<String> ids() throws SQLException {
        List<String> ids = new ArrayList<>();
        try (Connection connection = connect(); Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery("SELECT id FROM torg_image")) {
            while (rows.next()) {
                ids.add(rows.getString(1));
            }
        }
        return ids;
    }

    private static void update() throws Exception {
        URL[] sources = {TORG_CONTENT.getCanonicalFile().toURI().toURL()};
        try (URLClassLoader classLoader = new URLClassLoader(sources, LegalGraphicsIT.class.getClassLoader());
             Connection connection = connect()) {
            Database database = DatabaseFactory.getInstance()
                    .findCorrectDatabaseImplementation(new JdbcConnection(connection));
            database.setDefaultSchemaName("dcis");
            database.setLiquibaseSchemaName("dcis");
            try (Liquibase liquibase = new Liquibase(MASTER, new ClassLoaderResourceAccessor(classLoader), database)) {
                liquibase.update("");
            }
        }
    }

    private static Connection connect() throws SQLException {
        String url = POSTGRES.getJdbcUrl();
        return DriverManager.getConnection(url + (url.contains("?") ? "&" : "?") + "currentSchema=dcis",
                POSTGRES.getUsername(), POSTGRES.getPassword());
    }
}
