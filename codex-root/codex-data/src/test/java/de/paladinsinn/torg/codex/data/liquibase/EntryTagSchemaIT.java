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

/** The tag assignments of catalog entries (ADR-035): one row per entry and tag, removed with their tag. */
@Testcontainers
class EntryTagSchemaIT {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:19-alpine");

    @Test
    void assignmentsAreUniquePerEntryAndTagAndFollowTheirTag() throws Exception {
        DriverManagerDataSource source = new DriverManagerDataSource(
                postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        SpringLiquibase migration = new SpringLiquibase();
        migration.setDataSource(source);
        migration.setChangeLog("classpath:db/changelog/codex-schema.changelog-master.yaml");
        migration.afterPropertiesSet();
        JdbcTemplate jdbc = new JdbcTemplate(source);
        UUID tag = UUID.randomUUID();
        UUID entry = UUID.randomUUID();

        assertThat(jdbc.queryForObject("select count(*) from information_schema.columns"
                + " where table_name = 'torg_entry_tag' and is_nullable = 'NO'", Integer.class)).isEqualTo(3);
        jdbc.update("insert into torg_tag (id, name) values (?, 'Magic')", tag);
        jdbc.update("insert into torg_entry_tag (entry_id, entry_area, tag_id) values (?, 'SPELL', ?)", entry, tag);
        assertThatThrownBy(() -> jdbc.update(
                "insert into torg_entry_tag (entry_id, entry_area, tag_id) values (?, 'SPELL', ?)", entry, tag))
                .hasMessageContaining("pk_torg_entry_tag");
        assertThatThrownBy(() -> jdbc.update(
                "insert into torg_entry_tag (entry_id, entry_area, tag_id) values (?, 'SPELL', ?)", entry,
                UUID.randomUUID())).hasMessageContaining("fk_torg_entry_tag_tag");

        jdbc.update("delete from torg_tag where id = ?", tag);
        assertThat(jdbc.queryForObject("select count(*) from torg_entry_tag", Integer.class)).isZero();
    }
}
