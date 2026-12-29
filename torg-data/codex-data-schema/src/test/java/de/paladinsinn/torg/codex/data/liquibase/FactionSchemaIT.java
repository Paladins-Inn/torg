/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.liquibase;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The tables of the factions (ADR-019, ADR-043): defaults, slug rule, and the products of a faction. */
@Testcontainers
class FactionSchemaIT {
    private static final String INSERT = "insert into torg_faction(id, slug, name) values (?, ?, 'SYN faction')";

    @Container
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:19-alpine");

    private static JdbcTemplate jdbc;

    @BeforeAll
    static void migrate() throws Exception {
        var source = CodexSchema.dataSource(postgres);
        CodexSchema.migrate(source, "classpath:db/changelog/codex-schema.changelog-master.yaml");
        jdbc = new JdbcTemplate(source);
    }

    @Test
    void aNewFactionStartsUndeletedWithTheDefaultCosmAndRevision() {
        UUID id = UUID.randomUUID();
        jdbc.update(INSERT, id, "syn-defaults");

        Map<String, Object> row = jdbc.queryForMap("select cosm, editorial_revision, deleted, system_name, "
                + "logo_image_id, favicon_image_id, icon_image_id from torg_faction where id = ?", id);

        assertThat(row).containsEntry("cosm", "core-earth").containsEntry("editorial_revision", 0L)
                .containsEntry("deleted", null).containsEntry("system_name", null).containsEntry("logo_image_id", null)
                .containsEntry("favicon_image_id", null).containsEntry("icon_image_id", null);
    }

    @Test
    void theSlugOfADeletedFactionStaysTaken() {
        jdbc.update(INSERT, UUID.randomUUID(), "syn-taken");
        jdbc.update("update torg_faction set deleted = now() where slug = 'syn-taken'");
        UUID second = UUID.randomUUID();

        assertThatThrownBy(() -> jdbc.update(INSERT, second, "syn-taken")).isInstanceOf(DuplicateKeyException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"new", "a", "1st", "Upper", "with space", "a1b2c3d4-0000-4000-8000-000000000001"})
    void aValueOutsideTheSlugRuleIsRejected(final String slug) {
        UUID id = UUID.randomUUID();

        assertThatThrownBy(() -> jdbc.update(INSERT, id, slug)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void theProductDefaultsToTheFreeTierAndGoesWithTheFaction() {
        UUID id = UUID.randomUUID();
        jdbc.update(INSERT, id, "syn-products");
        jdbc.update("insert into torg_faction_products(faction_id) values (?)", id);

        assertThat(jdbc.queryForList("select product from torg_faction_products where faction_id = ?", String.class, id))
                .containsExactly("core-rulebook");

        jdbc.update("delete from torg_faction where id = ?", id);
        assertThat(jdbc.queryForObject("select count(*) from torg_faction_products where faction_id = ?", Integer.class,
                id)).isZero();
    }
}
