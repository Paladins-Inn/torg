/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.liquibase;

import liquibase.integration.spring.SpringLiquibase;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The start of the change log of the Torg Codex on existing data (ADR-066): without the revisions of {@code torg-persistence}
 * the audit tables wait; with them, every catalog entry gets its present state as the first revision. A second run changes
 * nothing. The largest category has about four times as many rows as in
 * the Torg Codex, and all data is synthetic.
 *
 * <p>The core modules are no dependencies of this module; the test reads their changelogs from the sources, like the stage
 * script of the schema image does.</p>
 */
@Testcontainers
class ChangeLogMigrationIT {
    private static final String CHANGELOG = "classpath:db/changelog/codex-schema.changelog-master.yaml";
    private static final File TORG_SECURITY = new File("../../core-root/torg-security/src/main/resources");
    private static final File TORG_PERSISTENCE = new File("../../core-root/torg-persistence/src/main/resources");
    private static final int AUDIT_TABLES = 57;
    private static final int ROWS = 5000;
    /** The columns whose audit column does not take every value of the table (ADR-066). */
    private static final String NARROW_AUDIT_COLUMNS = "SELECT b.table_name || '.' || b.column_name FROM information_schema.columns b"
            + " JOIN information_schema.columns a ON a.table_schema = b.table_schema AND a.table_name = b.table_name || '_aud'"
            + " AND a.column_name = b.column_name WHERE b.table_schema = current_schema()"
            + " AND a.data_type <> 'text' AND (a.data_type <> b.data_type"
            + " OR coalesce(a.character_maximum_length, 0) < coalesce(b.character_maximum_length, 0)"
            + " OR coalesce(a.numeric_precision, 0) < coalesce(b.numeric_precision, 0)) ORDER BY 1";

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:19-alpine");

    @Test
    void theExistingEntriesStartWithTheirPresentState() throws Exception {
        var source = CodexSchema.dataSource(POSTGRES);
        JdbcTemplate jdbc = new JdbcTemplate(source);
        migrate(source, TORG_SECURITY);
        assertThat(auditTables(jdbc)).as("without torg-persistence").isEmpty();
        insertData(jdbc);

        migrate(source, TORG_SECURITY, TORG_PERSISTENCE);

        List<String> tables = auditTables(jdbc);
        assertThat(tables).hasSize(AUDIT_TABLES);
        assertThat(jdbc.queryForList(NARROW_AUDIT_COLUMNS, String.class)).isEmpty();
        for (String table : tables) {
            assertThat(count(jdbc, table)).as(table).isPositive().isEqualTo(count(jdbc, table.replace("_aud", ""))
                    - ("torg_threat_equipment_aud".equals(table) ? 2 : 0));
            assertThat(jdbc.queryForList("SELECT DISTINCT revtype FROM " + table, Integer.class)).as(table)
                    .containsExactly(0);
        }
        assertThat(jdbc.queryForList("SELECT DISTINCT name_mod AND text_mod AND unique_mod AND wounds_mod"
                + " FROM torg_threat_aud", Boolean.class)).containsExactly(true);
        assertThat(jdbc.queryForList("SELECT DISTINCT setordinal FROM torg_vehicle_weaponry_aud ORDER BY 1",
                Integer.class)).containsExactly(0, 1);

        int revisions = count(jdbc, "torg_revision");
        migrate(source, TORG_SECURITY, TORG_PERSISTENCE);
        assertThat(count(jdbc, "torg_revision")).isEqualTo(revisions);
    }

    /** Every table gets rows; the threats, the largest category, get many of them with long texts. */
    private static void insertData(final JdbcTemplate jdbc) {
        jdbc.update("INSERT INTO torg_threat (id, name, text, quote, \"unique\") SELECT gen_random_uuid(),"
                + " 'SYN ' || i, repeat(md5(i::text), 40), 'SYN', false FROM generate_series(1, ?) i", ROWS);
        jdbc.update("INSERT INTO torg_threat_skills (threat_id, skill, value) SELECT id, 'syn-' || s, '9' FROM torg_threat,"
                + " generate_series(1, 10) s");
        jdbc.update("INSERT INTO torg_threat_special_abilities (threat_id, ability_name, ability_description)"
                + " SELECT id, 'SYN ' || s, text || text || text FROM torg_threat, generate_series(1, 3) s");
        jdbc.update("INSERT INTO torg_threat_equipment (threat_id, item_id) SELECT id, 'syn-item' FROM torg_threat");
        // A row twice and a row without a value are no members of their own.
        jdbc.update("INSERT INTO torg_threat_equipment (threat_id, item_id) SELECT id, item FROM (SELECT id FROM torg_threat"
                + " LIMIT 1) t, (VALUES ('syn-item'), (NULL)) AS v (item)");
        for (String type : List.of("cosm", "faction", "item", "miracle", "miracle_list", "perk", "perk_group", "power",
                "power_list", "race", "shard", "spell", "spell_list", "tag", "vehicle")) {
            String required = switch (type) {
                case "cosm", "faction" -> "slug";
                case "perk" -> "contradiction";
                case "race" -> "major";
                case "vehicle" -> "\"unique\"";
                default -> "slug_seed";
            };
            String value = List.of("slug", "slug_seed").contains(required) ? "'syn-slug'" : "false";
            jdbc.update("INSERT INTO torg_" + type + " (id, name, " + required + ") VALUES (gen_random_uuid(), 'SYN', "
                    + value + ")");
        }
        // The catalogue holds values that are longer than the usual ones.
        jdbc.update("UPDATE torg_shard SET possibilities = repeat('SYN ', 40), tapping_difficulty = repeat('SYN ', 40)");
        jdbc.update("UPDATE torg_vehicle SET passengers = repeat('SYN ', 40)");
        jdbc.update("INSERT INTO torg_publication (id, codex_id, name, primary_product_id) VALUES (gen_random_uuid(),"
                + " 'syn-pub', 'SYN', 1)");
        jdbc.update("INSERT INTO torg_publication_product_ids (publication_id, product_id) SELECT id, 1"
                + " FROM torg_publication");
        for (String type : List.of("cosm", "faction", "item", "miracle", "perk", "power", "race", "shard", "spell",
                "threat", "vehicle")) {
            jdbc.update("INSERT INTO torg_" + type + "_products (" + type + "_id, product) SELECT id, 'syn-pub' FROM torg_"
                    + type);
        }
        jdbc.update("INSERT INTO torg_perk_group_products (group_id, product) SELECT id, 'syn-pub' FROM torg_perk_group");
        for (String type : List.of("item", "perk", "shard", "threat", "vehicle")) {
            jdbc.update("INSERT INTO torg_" + type + "_cosms (" + type + "_id, cosm) SELECT id, 'syn' FROM torg_" + type);
        }
        for (String type : List.of("miracle", "power", "spell")) {
            jdbc.update("INSERT INTO torg_" + type + "_required_skills (" + type + "_id, skill, required_value)"
                    + " SELECT id, 'syn', 8 FROM torg_" + type);
            String list = "torg_" + type + "_list";
            jdbc.update("INSERT INTO " + list + "_products (list_id, product) SELECT id, 'syn-pub' FROM " + list);
            jdbc.update("INSERT INTO " + list + "_cosms (list_id, cosm) SELECT id, 'syn' FROM " + list);
            jdbc.update("INSERT INTO " + list + "_unlocking_perks (list_id, perk_slug) SELECT id, 'syn' FROM " + list);
            jdbc.update("INSERT INTO " + list + "_entries (list_id, entry_order, " + type + "_id) SELECT l.id, 0, e.id"
                    + " FROM " + list + " l, torg_" + type + " e");
        }
        jdbc.update("INSERT INTO torg_cosm_axioms (cosm_id, axiom, value) SELECT id, 'magic', 8 FROM torg_cosm");
        jdbc.update("INSERT INTO torg_race_attribute_limits (race_id, attribute, max_value) SELECT id, 'mind', 8"
                + " FROM torg_race");
        jdbc.update("INSERT INTO torg_threat_perks (threat_id, perk_id) SELECT id, 'syn-perk' FROM torg_threat");
        jdbc.update("INSERT INTO torg_vehicle_weaponry (vehicle_id, weapon_id, amount) SELECT v.id, i.id, a FROM"
                + " torg_vehicle v, torg_item i, (VALUES ('1'), ('2')) AS amounts (a)");
    }

    private static List<String> auditTables(final JdbcTemplate jdbc) {
        return jdbc.queryForList("SELECT table_name FROM information_schema.tables WHERE table_schema = 'codex'"
                + " AND table_name LIKE '%\\_aud' AND table_name NOT LIKE 'torg_user_profile%' ORDER BY 1", String.class);
    }

    private static int count(final JdbcTemplate jdbc, final String table) {
        return jdbc.queryForObject("SELECT count(*) FROM " + table, Integer.class);
    }

    /** Applies the schema master like the database updater, a Spring Boot application. */
    private static void migrate(final DriverManagerDataSource source, final File... modules) throws Exception {
        List<URL> urls = new ArrayList<>();
        for (File module : modules) {
            urls.add(module.getCanonicalFile().toURI().toURL());
        }
        SpringLiquibase migration = new SpringLiquibase();
        migration.setDataSource(source);
        migration.setChangeLog(CHANGELOG);
        migration.setDefaultSchema(CodexSchema.NAME);
        migration.setLiquibaseSchema(CodexSchema.NAME);
        try (URLClassLoader loader = new URLClassLoader(urls.toArray(URL[]::new),
                ChangeLogMigrationIT.class.getClassLoader())) {
            migration.setResourceLoader(new DefaultResourceLoader(loader));
            migration.afterPropertiesSet();
        }
    }
}
