/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.liquibase;

import liquibase.integration.spring.SpringLiquibase;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.containers.PostgreSQLContainer;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The editorial columns {@code editorial_revision} and {@code slug_seed} of the schema master (ADR-047): writers that
 * do not know them still work, and rows stay unchanged when the schema master runs again on a database it built.
 */
@Testcontainers
class EditorialSchemaIT {
    private static final String SCHEMA_MASTER = "db/changelog/codex-schema.changelog-master.yaml";
    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:19-alpine");

    @Test
    void freshDatabaseAcceptsLegacyWritersAndPreservesRows() throws Exception {
        var source = source("public");
        var jdbc = new JdbcTemplate(source);
        migrate(source, SCHEMA_MASTER);
        UUID before = UUID.randomUUID();
        insertLegacy(jdbc, before);
        migrate(source, SCHEMA_MASTER);
        assertLegacy(jdbc, before);
        UUID after = UUID.randomUUID();
        insertLegacy(jdbc, after);
        assertLegacy(jdbc, after);
        // 14 product-bound areas, publications, and tags; the baseline never creates torg_article.
        assertThat(jdbc.queryForObject("""
                select count(*) from information_schema.columns where table_schema=current_schema()
                and column_name='editorial_revision' and is_nullable='NO' and data_type='bigint'
                """, Integer.class)).isEqualTo(16);
        assertThat(jdbc.queryForObject("""
                select count(*) from information_schema.columns where table_schema=current_schema()
                and column_name='slug_seed' and is_nullable='YES'
                """, Integer.class)).isEqualTo(16);
    }

    private static void insertLegacy(JdbcTemplate jdbc, UUID id) {
        jdbc.update("insert into torg_spell(id,name,text) values (?, 'fixture','unchanged')", id);
        jdbc.update("insert into torg_spell_products(spell_id,product) values (?, 'fixture-a')", id);
    }

    private static void assertLegacy(JdbcTemplate jdbc, UUID id) {
        assertThat(jdbc.queryForObject("""
                select count(*) from torg_spell s join torg_spell_products p on p.spell_id=s.id
                where s.id=? and p.product='fixture-a' and s.text='unchanged'
                and s.editorial_revision=0 and s.slug_seed is null
                """, Integer.class, id)).isOne();
    }

    private static DriverManagerDataSource source(String schema) {
        String url = postgres.getJdbcUrl();
        return new DriverManagerDataSource(url + (url.contains("?") ? "&" : "?") + "currentSchema=" + schema,
                postgres.getUsername(), postgres.getPassword());
    }

    private static void migrate(DriverManagerDataSource source, String path) throws Exception {
        var migration = new SpringLiquibase();
        migration.setDataSource(source);
        migration.setChangeLog("classpath:" + path);
        migration.afterPropertiesSet();
    }
}
