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

@Testcontainers
class EditorialSchemaIT {
    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Test
    void freshAndUpgradedDatabasesAcceptLegacyWritersAndPreserveRows() throws Exception {
        var root = source("public");
        var admin = new JdbcTemplate(root);
        for (String schema : new String[]{"fresh", "upgraded"}) {
            admin.execute("create schema " + schema);
            var source = source(schema);
            var jdbc = new JdbcTemplate(source);
            UUID old = UUID.randomUUID();
            if (schema.equals("upgraded")) {
                migrate(source, "db/changelog/torg-data-entity.yaml");
                migrate(source, "db/changelog/data-fix-lists.yaml");
                insertLegacy(jdbc, old);
            }
            migrate(source, "liquibase/catalog-schema-only.yaml");
            if (schema.equals("upgraded")) assertLegacy(jdbc, old);
            UUID after = UUID.randomUUID();
            insertLegacy(jdbc, after);
            assertLegacy(jdbc, after);
            assertThat(jdbc.queryForObject("""
                    select count(*) from information_schema.columns where table_schema=current_schema()
                    and column_name='editorial_revision' and is_nullable='NO' and data_type='bigint'
                    """, Integer.class)).isEqualTo(17);
            assertThat(jdbc.queryForObject("""
                    select count(*) from information_schema.columns where table_schema=current_schema()
                    and column_name='slug_seed' and is_nullable='YES'
                    """, Integer.class)).isEqualTo(17);
        }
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
