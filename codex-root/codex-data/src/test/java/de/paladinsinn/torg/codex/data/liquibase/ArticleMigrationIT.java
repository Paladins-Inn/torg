/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.liquibase;

import liquibase.integration.spring.SpringLiquibase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Data-only migrations that retire the database articles (ADR-045): {@code 2026-12-15-001-migrate} copies the 1.3.1
 * changelog into the Changelog row for migration purposes, {@code 2026-12-15-002-migrate} removes the orphaned tag
 * assignments of the article area. Each changeset runs against the schema-only catalog with hand-made rows.
 */
@SpringBootTest(properties = "spring.liquibase.change-log=classpath:liquibase/catalog-schema-only.yaml")
@Testcontainers
@ActiveProfiles("test")
@DisplayName("Retired database articles (ADR-045)")
class ArticleMigrationIT {
    private static final String CHANGELOG_TEXT = "classpath:db/changelog/2026-12-15-001-migrate.yaml";
    private static final String ARTICLE_TAGS = "classpath:db/changelog/2026-12-15-002-migrate.yaml";
    private static final UUID CHANGELOG = UUID.fromString("b3a08d46-d21c-48f4-a733-db747f9051f3");
    private static final UUID CREDITS = UUID.fromString("64e12c96-cd8f-41b4-8c90-b047428f0dba");

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private DataSource dataSource;

    @BeforeEach
    void clean() {
        jdbc.update("DELETE FROM torg_entry_tag");
        jdbc.update("DELETE FROM torg_tag");
        jdbc.update("DELETE FROM torg_article");
        jdbc.update("DELETE FROM databasechangelog WHERE id LIKE '2026-12-15-00%-migrate'");
    }

    @Test
    @DisplayName("Replaces only the Changelog text with the 1.3.1 changelog")
    void replacesOnlyTheChangelogText() throws Exception {
        article(CHANGELOG, "Changelog", "[HTML:<strong>2023-06-19:</strong>]\n• old entry");
        article(CREDITS, "credits", "• icons");

        migrate(CHANGELOG_TEXT);

        String text = text(CHANGELOG);
        assertThat(text).startsWith("## Version 1.3.1 (2026-12-15)\n")
                .contains("## Old Changelog")
                .endsWith("• added this changelog")
                .doesNotContain("---", "title:");
        assertThat(text(CREDITS)).isEqualTo("• icons");
    }

    @Test
    @DisplayName("Is a no-op without the Changelog row")
    void isANoOpWithoutTheChangelogRow() throws Exception {
        article(CREDITS, "credits", "• icons");

        migrate(CHANGELOG_TEXT);

        assertThat(jdbc.queryForObject("SELECT count(*) FROM torg_article", Integer.class)).isEqualTo(1);
        assertThat(text(CREDITS)).isEqualTo("• icons");
    }

    @Test
    @DisplayName("Removes the tag assignments of the article area and keeps all others")
    void removesOnlyTheArticleTagAssignments() throws Exception {
        UUID tag = UUID.randomUUID();
        jdbc.update("INSERT INTO torg_tag (id, name) VALUES (?, ?)", tag, "Rules");
        UUID perk = UUID.randomUUID();
        assign(CHANGELOG, "ARTICLE", tag);
        assign(perk, "PERK", tag);

        migrate(ARTICLE_TAGS);

        assertThat(jdbc.queryForList("SELECT entry_area FROM torg_entry_tag", String.class)).isEqualTo(List.of("PERK"));
    }

    private void migrate(final String changelog) throws Exception {
        SpringLiquibase liquibase = new SpringLiquibase();
        liquibase.setDataSource(dataSource);
        liquibase.setChangeLog(changelog);
        liquibase.setResourceLoader(new DefaultResourceLoader());
        liquibase.afterPropertiesSet();
    }

    private void article(final UUID id, final String name, final String text) {
        jdbc.update("INSERT INTO torg_article (id, name, text) VALUES (?, ?, ?)", id, name, text);
    }

    private void assign(final UUID entry, final String area, final UUID tag) {
        jdbc.update("INSERT INTO torg_entry_tag (entry_id, entry_area, tag_id) VALUES (?, ?, ?)", entry, area, tag);
    }

    private String text(final UUID id) {
        return jdbc.queryForObject("SELECT text FROM torg_article WHERE id = ?", String.class, id);
    }
}
