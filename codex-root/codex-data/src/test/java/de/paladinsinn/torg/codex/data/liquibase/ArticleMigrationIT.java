/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package de.paladinsinn.torg.codex.data.liquibase;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.MountableFile;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Retired database articles (ADR-045, ADR-047): articles are files, so the schema baseline never creates the table
 * {@code torg_article}, and the chain has no changeset that drops it.
 */
@SpringBootTest(properties = "spring.liquibase.change-log=classpath:db/changelog/codex-schema.changelog-master.yaml")
@Testcontainers
@ActiveProfiles("test")
@DisplayName("Retired database articles (ADR-045)")
class ArticleMigrationIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:19-alpine")
            .withCopyFileToContainer(MountableFile.forClasspathResource("codex-schema.sql"),
                    "/docker-entrypoint-initdb.d/codex-schema.sql");

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    @DisplayName("A fresh schema has no article table")
    void aFreshSchemaHasNoArticleTable() {
        assertThat(articleTables()).isZero();
    }

    private int articleTables() {
        Integer tables = jdbc.queryForObject("SELECT count(*) FROM information_schema.tables "
                + "WHERE table_schema = current_schema() AND table_name = 'torg_article'", Integer.class);
        return tables == null ? 0 : tables;
    }
}
