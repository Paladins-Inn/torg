/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.liquibase;

import liquibase.integration.spring.SpringLiquibase;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Verifies the {@code torg_deck}/{@code torg_deck_card} DDL shape (ADR-032) in isolation, against
 * the schema master {@code db/changelog/codex-schema.changelog-master.yaml}, which holds no data.
 */
@Testcontainers
class DeckSchemaIT {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:19-alpine");

    private JdbcTemplate migrateSchemaOnly() throws Exception {
        DriverManagerDataSource source = new DriverManagerDataSource(
                postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        SpringLiquibase migration = new SpringLiquibase();
        migration.setDataSource(source);
        migration.setChangeLog("classpath:db/changelog/codex-schema.changelog-master.yaml");
        migration.afterPropertiesSet();
        return new JdbcTemplate(source);
    }

    @Test
    void decksAndDeckCardsTablesExistWithTheExpectedColumnsForeignKeyAndIndex() throws Exception {
        JdbcTemplate jdbc = migrateSchemaOnly();

        assertThat(jdbc.queryForObject(
                "select count(*) from information_schema.columns where table_name = 'torg_deck'",
                Integer.class)).isEqualTo(7);
        assertThat(jdbc.queryForObject(
                "select count(*) from information_schema.columns where table_name = 'torg_deck_card'",
                Integer.class)).isEqualTo(4);

        assertThat(jdbc.queryForObject(
                "select count(*) from information_schema.table_constraints "
                        + "where table_name = 'torg_deck' and constraint_type = 'UNIQUE'",
                Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "select count(*) from information_schema.table_constraints "
                        + "where table_name = 'torg_deck_card' and constraint_type = 'FOREIGN KEY'",
                Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "select count(*) from pg_indexes where tablename = 'torg_deck_card' "
                        + "and indexname = 'idx_torg_deck_card_deck'",
                Integer.class)).isEqualTo(1);
    }

    @Test
    void slugMustBeUniqueAndCardsCascadeOnDeckDeletion() throws Exception {
        JdbcTemplate jdbc = migrateSchemaOnly();
        UUID deckId = UUID.randomUUID();
        jdbc.update("insert into torg_deck(id, slug, name, deck_type, cosm_slug, cosm_name, display_order) "
                + "values (?, 'aysle-cosm', 'Aysle - Cosm Deck', 'COSM', 'aysle', 'Aysle', 20)", deckId);

        assertThatThrownBy(() -> jdbc.update(
                "insert into torg_deck(id, slug, name, deck_type, cosm_slug, cosm_name, display_order) "
                        + "values (?, 'aysle-cosm', 'Duplicate', 'COSM', 'aysle', 'Aysle', 20)", UUID.randomUUID()))
                .isInstanceOf(Exception.class);

        jdbc.update("insert into torg_deck_card(deck_id, card_code, publication_codex_id, card_order) "
                + "values (?, '01', 'deck-core', 1)", deckId);
        assertThat(jdbc.queryForObject(
                "select count(*) from torg_deck_card where deck_id = ?", Integer.class, deckId)).isEqualTo(1);

        jdbc.update("delete from torg_deck where id = ?", deckId);
        assertThat(jdbc.queryForObject(
                "select count(*) from torg_deck_card where deck_id = ?", Integer.class, deckId)).isZero();
    }
}
