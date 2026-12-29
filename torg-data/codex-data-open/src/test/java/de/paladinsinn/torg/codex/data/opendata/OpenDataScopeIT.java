/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.opendata;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Data check of the open data (ADR-047): the open master changelog builds the schema and the open loads, and this
 * check pins the scope of the data. A change of the open data that changes the scope fails here first. The rule is the
 * table "Open and Closed Rows" of ADR-047: an entry is open only when its products contain the free tier, the open data
 * holds no purchase teasers, and child rows and link rows exist only under open entries.
 */
@SpringBootTest
@Testcontainers
@ActiveProfiles("test")
@DisplayName("Scope of the open data")
class OpenDataScopeIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:19-alpine")
            .withInitScript("codex-schema.sql");

    @Autowired
    private JdbcTemplate jdbc;

    /** The revisions of the change log and the suffix of its audit tables (ADR-066). */
    private static final String REVISIONS = "torg_revision";
    private static final String AUDIT_SUFFIX = "_aud";

    /** Every table of the schema except those of the change log, with the rows that the open master loads. */
    private static final Map<String, Integer> ROWS = Map.ofEntries(
            Map.entry("torg_publication", 76), Map.entry("torg_publication_product_ids", 118), Map.entry("torg_tag", 25),
            Map.entry("torg_entry_tag", 0), Map.entry("torg_deck", 0), Map.entry("torg_deck_card", 0),
            Map.entry("torg_editorial_audit", 0), Map.entry("torg_editorial_audit_review", 0),
            Map.entry("torg_editorial_identity", 0), Map.entry("torg_editorial_publication_resource", 0),
            Map.entry("torg_faction", 11), Map.entry("torg_faction_products", 11),
            Map.entry("torg_cosm", 10), Map.entry("torg_cosm_axioms", 32), Map.entry("torg_cosm_products", 10),
            Map.entry("torg_item", 279), Map.entry("torg_item_cosms", 279), Map.entry("torg_item_products", 333),
            Map.entry("torg_miracle", 17), Map.entry("torg_miracle_products", 17),
            Map.entry("torg_miracle_required_skills", 17), Map.entry("torg_miracle_list", 8),
            Map.entry("torg_miracle_list_cosms", 8), Map.entry("torg_miracle_list_entries", 68),
            Map.entry("torg_miracle_list_products", 11), Map.entry("torg_miracle_list_unlocking_perks", 10),
            Map.entry("torg_perk", 92), Map.entry("torg_perk_cosms", 140), Map.entry("torg_perk_products", 98),
            Map.entry("torg_perk_group", 18), Map.entry("torg_perk_group_products", 140),
            Map.entry("torg_power", 21), Map.entry("torg_power_products", 23),
            Map.entry("torg_power_required_skills", 21), Map.entry("torg_power_list", 3),
            Map.entry("torg_power_list_cosms", 3), Map.entry("torg_power_list_entries", 36),
            Map.entry("torg_power_list_products", 3), Map.entry("torg_power_list_unlocking_perks", 3),
            Map.entry("torg_race", 4), Map.entry("torg_race_attribute_limits", 20), Map.entry("torg_race_products", 4),
            Map.entry("torg_shard", 8), Map.entry("torg_shard_cosms", 8), Map.entry("torg_shard_products", 8),
            Map.entry("torg_spell", 31), Map.entry("torg_spell_products", 31),
            Map.entry("torg_spell_required_skills", 31), Map.entry("torg_spell_list", 6),
            Map.entry("torg_spell_list_cosms", 6), Map.entry("torg_spell_list_entries", 86),
            Map.entry("torg_spell_list_products", 10), Map.entry("torg_spell_list_unlocking_perks", 6),
            Map.entry("torg_threat", 31), Map.entry("torg_threat_cosms", 31), Map.entry("torg_threat_equipment", 28),
            Map.entry("torg_threat_perks", 15), Map.entry("torg_threat_products", 127),
            Map.entry("torg_threat_skills", 283), Map.entry("torg_threat_special_abilities", 80),
            Map.entry("torg_vehicle", 66), Map.entry("torg_vehicle_cosms", 66), Map.entry("torg_vehicle_products", 91),
            Map.entry("torg_vehicle_weaponry", 37));

    @Test
    @DisplayName("the open master creates exactly the tables of the schema codex, and not torg_article")
    void theSchemaHasTheExpectedTables() {
        Set<String> tables = new TreeSet<>(jdbc.queryForList(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = 'codex'", String.class));

        assertThat(tables).contains(REVISIONS).doesNotContain("torg_article")
                .filteredOn(table -> !isChangeLog(table))
                .containsExactlyInAnyOrderElementsOf(Stream.concat(ROWS.keySet().stream(),
                        Stream.of("databasechangelog", "databasechangeloglock")).toList());
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM information_schema.tables WHERE table_schema = 'public'", Integer.class))
                .as("all objects of the Torg Codex live in the schema codex (ADR-047)")
                .isZero();
    }

    @Test
    @DisplayName("the change log belongs to the tables of the schema and holds only the first revision of the schema")
    void theChangeLogHoldsOnlyTheFirstRevision() {
        List<String> auditTables = jdbc.queryForList(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = 'codex'", String.class)
                .stream().filter(table -> table.endsWith(AUDIT_SUFFIX)).toList();

        // The schema starts the change log before the data loads, so its first revision finds no entry (ADR-066).
        assertThat(count("SELECT count(*) FROM " + REVISIONS)).isEqualTo(1);
        assertThat(auditTables).isNotEmpty().allSatisfy(table -> {
            assertThat(ROWS).containsKey(table.substring(0, table.length() - AUDIT_SUFFIX.length()));
            assertThat(count("SELECT count(*) FROM " + table)).as(table).isZero();
        });
    }

    private static boolean isChangeLog(final String table) {
        return table.equals(REVISIONS) || table.endsWith(AUDIT_SUFFIX);
    }

    @Test
    @DisplayName("the changelog history holds the baseline, the open load, and the version tags, and none failed")
    void theOpenMasterRanTheSchemaAndTheOpenLoad() {
        assertThat(jdbc.queryForList("SELECT id FROM databasechangelog ORDER BY orderexecuted", String.class))
                .containsExactly("2026-12-28-001-expand", "2026-12-17-001-baseline", "2026-12-29-001-expand",
                        "2026-12-29-301-expand", "2026-12-29-303-expand", "2026-12-29-302-migrate", "codex-data-version",
                        "2026-12-17-003-migrate", "2026-12-29-002-migrate", "codex-data-open-version");
        assertThat(jdbc.queryForList("SELECT DISTINCT exectype FROM databasechangelog", String.class))
                .containsExactly("EXECUTED");
        assertThat(jdbc.queryForObject("SELECT NOT locked FROM databasechangeloglock", Boolean.class)).isTrue();
    }

    @ParameterizedTest(name = "{0} holds {1} rows")
    @MethodSource("expectedRows")
    void everyTableHoldsItsExpectedNumberOfRows(final String table, final int expected) {
        assertThat(jdbc.queryForObject("SELECT count(*) FROM " + table, Integer.class)).isEqualTo(expected);
    }

    static Stream<org.junit.jupiter.params.provider.Arguments> expectedRows() {
        return ROWS.keySet().stream().sorted()
                .map(table -> org.junit.jupiter.params.provider.Arguments.of(table, ROWS.get(table)));
    }

    @ParameterizedTest(name = "{0}: {1} fully open, {2} teaser rows")
    @CsvSource({
            "torg_cosm, 10, 0", "torg_item, 279, 0", "torg_miracle, 17, 0", "torg_miracle_list, 8, 0", "torg_perk, 92, 0",
            "torg_perk_group, 18, 0", "torg_power, 21, 0", "torg_power_list, 3, 0", "torg_race, 4, 0",
            "torg_shard, 8, 0", "torg_spell, 31, 0", "torg_spell_list, 6, 0", "torg_threat, 31, 0",
            "torg_vehicle, 66, 0"
    })
    void everyEntryTableHoldsItsFullyOpenAndItsTeaserRows(final String table, final int open, final int teaser) {
        OpenArea area = area(table);

        assertThat(count("SELECT count(*) FROM " + table + " e WHERE " + area.fullyOpen())).as("fully open")
                .isEqualTo(open);
        assertThat(count("SELECT count(*) FROM " + table + " e WHERE " + area.teaser())).as("teaser rows")
                .isEqualTo(teaser);
        assertThat(count("SELECT count(*) FROM " + table + " e WHERE " + area.withoutProducts()))
                .as("entries without products").isZero();
    }

    @ParameterizedTest(name = "{0}: a teaser row keeps only its teaser columns")
    @MethodSource("areas")
    void aTeaserRowKeepsOnlyItsTeaserColumns(final OpenArea area) {
        String teaserColumns = "ARRAY['" + String.join("','", OpenArea.TEASER_COLUMNS) + "']";

        assertThat(count("SELECT count(*) FROM " + area.table() + " e WHERE " + area.teaser()
                + " AND EXISTS (SELECT 1 FROM jsonb_each(to_jsonb(e) - " + teaserColumns + ") kv "
                + "WHERE kv.value NOT IN ('null'::jsonb, 'false'::jsonb, '0'::jsonb))"))
                .as("teaser rows of %s with content", area.table()).isZero();
    }

    @ParameterizedTest(name = "{0}: a fully open row holds its content")
    @MethodSource("areas")
    void aFullyOpenRowHoldsContent(final OpenArea area) {
        String teaserColumns = "ARRAY['" + String.join("','", OpenArea.TEASER_COLUMNS) + "']";

        assertThat(count("SELECT count(*) FROM " + area.table() + " e WHERE " + area.fullyOpen()
                + " AND NOT EXISTS (SELECT 1 FROM jsonb_each(to_jsonb(e) - " + teaserColumns + ") kv "
                + "WHERE kv.value NOT IN ('null'::jsonb, 'false'::jsonb, '0'::jsonb))"))
                .as("fully open rows of %s without content", area.table()).isZero();
    }

    static Stream<OpenArea> areas() {
        return OpenArea.ALL.stream();
    }

    @ParameterizedTest(name = "{0} holds rows only of fully open {2}")
    @CsvSource({
            "torg_cosm_axioms, cosm_id, torg_cosm", "torg_item_cosms, item_id, torg_item",
            "torg_miracle_list_cosms, list_id, torg_miracle_list",
            "torg_miracle_list_unlocking_perks, list_id, torg_miracle_list",
            "torg_miracle_required_skills, miracle_id, torg_miracle", "torg_perk_cosms, perk_id, torg_perk",
            "torg_power_list_cosms, list_id, torg_power_list",
            "torg_power_list_unlocking_perks, list_id, torg_power_list",
            "torg_power_required_skills, power_id, torg_power", "torg_race_attribute_limits, race_id, torg_race",
            "torg_shard_cosms, shard_id, torg_shard", "torg_spell_list_cosms, list_id, torg_spell_list",
            "torg_spell_list_unlocking_perks, list_id, torg_spell_list",
            "torg_spell_required_skills, spell_id, torg_spell", "torg_threat_cosms, threat_id, torg_threat",
            "torg_threat_equipment, threat_id, torg_threat", "torg_threat_perks, threat_id, torg_threat",
            "torg_threat_skills, threat_id, torg_threat", "torg_threat_special_abilities, threat_id, torg_threat",
            "torg_vehicle_cosms, vehicle_id, torg_vehicle"
    })
    void childRowsExistOnlyUnderFullyOpenParents(final String child, final String owner, final String parent) {
        OpenArea area = area(parent);

        assertThat(count("SELECT count(*) FROM " + child + " c WHERE NOT EXISTS (SELECT 1 FROM " + parent
                + " e WHERE e.id = c." + owner + " AND " + area.fullyOpen() + ")")).isZero();
    }

    @ParameterizedTest(name = "{0} links only fully open entries ({2} and {4})")
    @CsvSource({
            "torg_miracle_list_entries, list_id, torg_miracle_list, miracle_id, torg_miracle",
            "torg_power_list_entries, list_id, torg_power_list, power_id, torg_power",
            "torg_spell_list_entries, list_id, torg_spell_list, spell_id, torg_spell",
            "torg_vehicle_weaponry, vehicle_id, torg_vehicle, weapon_id, torg_item"
    })
    void linkRowsConnectOnlyFullyOpenEntries(final String link, final String ownerColumn, final String ownerTable,
                                             final String targetColumn, final String targetTable) {
        OpenArea target = area(targetTable);

        assertThat(count("SELECT count(*) FROM " + link)).as("rows of %s", link).isPositive();
        assertThat(count("SELECT count(*) FROM " + link + " l WHERE NOT EXISTS (SELECT 1 FROM " + targetTable
                + " e WHERE e.id = l." + targetColumn + " AND " + target.fullyOpen() + ")"))
                .as("%s rows that point to a %s that is no fully open entry", link, targetTable).isZero();
        assertThat(count("SELECT count(*) FROM " + link + " l WHERE NOT EXISTS (SELECT 1 FROM " + ownerTable
                + " e WHERE e.id = l." + ownerColumn + " AND " + area(ownerTable).fullyOpen() + ")"))
                .as("%s rows of an owner that is no fully open entry", link).isZero();
    }

    @Test
    @DisplayName("no entry tag points to a teaser row")
    void noEntryTagPointsToATeaserRow() {
        String teasers = OpenArea.ALL.stream()
                .map(area -> "SELECT e.id FROM " + area.table() + " e WHERE " + area.teaser())
                .reduce((left, right) -> left + " UNION ALL " + right).orElseThrow();

        assertThat(count("SELECT count(*) FROM torg_entry_tag WHERE entry_id IN (" + teasers + ")")).isZero();
    }

    @Test
    @DisplayName("product ids belong to publications, and every publication product is distinct")
    void everyProductIdBelongsToAPublication() {
        assertThat(count("SELECT count(*) FROM torg_publication_product_ids i WHERE NOT EXISTS "
                + "(SELECT 1 FROM torg_publication p WHERE p.id = i.publication_id)")).isZero();
        assertThat(count("SELECT count(*) FROM (SELECT DISTINCT publication_id, product_id "
                + "FROM torg_publication_product_ids) d")).isEqualTo(count("SELECT count(*) FROM torg_publication_product_ids"));
    }

    @Test
    @DisplayName("every product of an entry names a publication, and the free tier is a publication")
    void everyEntryProductNamesAPublication() {
        List<String> publications = jdbc.queryForList("SELECT codex_id FROM torg_publication", String.class);

        assertThat(publications).contains(OpenArea.FREE_TIER);
        for (OpenArea area : OpenArea.ALL) {
            assertThat(jdbc.queryForList("SELECT DISTINCT product FROM " + area.products(), String.class))
                    .as("products of %s", area.table()).isSubsetOf(publications);
        }
    }

    @Test
    @DisplayName("no deck, no deck card, and no editorial runtime row is open data")
    void decksAndEditorialRuntimeRowsAreNotOpenData() {
        for (String table : List.of("torg_deck", "torg_deck_card", "torg_editorial_audit",
                "torg_editorial_audit_review", "torg_editorial_identity", "torg_editorial_publication_resource")) {
            assertThat(count("SELECT count(*) FROM " + table)).as(table).isZero();
        }
    }

    private static OpenArea area(final String table) {
        return OpenArea.ALL.stream().filter(candidate -> candidate.table().equals(table)).findFirst().orElseThrow();
    }

    private int count(final String sql) {
        Integer result = jdbc.queryForObject(sql, Integer.class);
        return result == null ? 0 : result;
    }
}
