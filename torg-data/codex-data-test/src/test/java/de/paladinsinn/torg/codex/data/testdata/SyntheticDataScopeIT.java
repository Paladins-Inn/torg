/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.testdata;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Data check of the synthetic base data (ADR-047, concept "Testing"): the test master changelog builds the schema of
 * {@code codex-data} and loads the synthetic data, and this check pins its scope. A change of the base data that
 * changes the scope fails here first, before the tests of the consuming modules.
 */
@SpringBootTest
@Testcontainers
@ActiveProfiles("test")
@DisplayName("Scope of the synthetic base data")
class SyntheticDataScopeIT {

    private static final String CORE = "core-rulebook";
    private static final String AYSLE = "sourcebook-aysle";
    private static final String THIRD = "syn-third-product";

    /** A catalog table stays well below this size, so no table pages with the base data alone. */
    private static final int PAGE_THRESHOLD = 250;

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:19-alpine")
            .withInitScript("codex-schema.sql");

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private DataSource dataSource;

    @ParameterizedTest(name = "{0} holds {1} rows")
    @CsvSource({
            "torg_publication, 7", "torg_publication_product_ids, 8", "torg_tag, 3", "torg_entry_tag, 5",
            "torg_cosm, 4", "torg_item, 4", "torg_miracle, 4", "torg_miracle_list, 4", "torg_perk, 5",
            "torg_perk_group, 4", "torg_power, 4", "torg_power_list, 4", "torg_race, 4", "torg_shard, 4",
            "torg_spell, 4", "torg_spell_list, 4", "torg_threat, 4", "torg_vehicle, 4", "torg_deck, 5",
            "torg_deck_card, 17", "torg_faction, 4"
    })
    void everyAreaHoldsItsExpectedNumberOfRows(final String table, final int expected) {
        int rows = count("SELECT count(*) FROM " + table);

        assertThat(rows).isEqualTo(expected).isLessThan(PAGE_THRESHOLD);
    }

    @ParameterizedTest(name = "{0} covers every ownership variant")
    @CsvSource({
            "torg_cosm, torg_cosm_products, cosm_id", "torg_item, torg_item_products, item_id",
            "torg_miracle, torg_miracle_products, miracle_id", "torg_miracle_list, torg_miracle_list_products, list_id",
            "torg_perk, torg_perk_products, perk_id", "torg_perk_group, torg_perk_group_products, group_id",
            "torg_power, torg_power_products, power_id", "torg_power_list, torg_power_list_products, list_id",
            "torg_race, torg_race_products, race_id", "torg_shard, torg_shard_products, shard_id",
            "torg_spell, torg_spell_products, spell_id", "torg_spell_list, torg_spell_list_products, list_id",
            "torg_threat, torg_threat_products, threat_id", "torg_vehicle, torg_vehicle_products, vehicle_id",
            "torg_faction, torg_faction_products, faction_id"
    })
    void everyProductBoundAreaCoversEveryCensoringCase(final String table, final String products,
                                                       final String owner) {
        List<String> productSets = jdbc.queryForList("SELECT coalesce((SELECT string_agg(p.product, ',' ORDER BY "
                + "p.product) FROM " + products + " p WHERE p." + owner + " = e.id), '') FROM " + table + " e",
                String.class);

        assertThat(productSets).as("a free entry").anySatisfy(set -> assertThat(set).contains(CORE));
        assertThat(productSets).as("Aysle and third product, third product only, without product")
                .contains(AYSLE + "," + THIRD, THIRD, "");
    }

    /**
     * Rebuilds the purpose of the former {@code CatalogDataFixMigrationIT} on the synthetic data (ADR-019): an entry
     * without products is hidden (fail closed), so only the entries made for that case lack products.
     */
    @ParameterizedTest(name = "{0}: only the fail-closed entries lack products")
    @CsvSource({
            "torg_cosm, torg_cosm_products, cosm_id", "torg_item, torg_item_products, item_id",
            "torg_miracle, torg_miracle_products, miracle_id", "torg_miracle_list, torg_miracle_list_products, list_id",
            "torg_perk, torg_perk_products, perk_id", "torg_perk_group, torg_perk_group_products, group_id",
            "torg_power, torg_power_products, power_id", "torg_power_list, torg_power_list_products, list_id",
            "torg_race, torg_race_products, race_id", "torg_shard, torg_shard_products, shard_id",
            "torg_spell, torg_spell_products, spell_id", "torg_spell_list, torg_spell_list_products, list_id",
            "torg_threat, torg_threat_products, threat_id", "torg_vehicle, torg_vehicle_products, vehicle_id",
            "torg_faction, torg_faction_products, faction_id"
    })
    void onlyTheFailClosedEntriesLackProducts(final String table, final String products, final String owner) {
        List<String> withoutProducts = jdbc.queryForList("SELECT e.name FROM " + table + " e WHERE NOT EXISTS "
                + "(SELECT 1 FROM " + products + " p WHERE p." + owner + " = e.id)", String.class);

        assertThat(withoutProducts).singleElement().asString().endsWith("-Unassigned");
    }

    /** Each perk group holds exactly the union of the products of its perks (ADR-019, data correction rule). */
    @Test
    void everyPerkGroupHoldsExactlyTheProductsOfItsPerks() {
        List<Map<String, Object>> groups = jdbc.queryForList("""
                SELECT g.name,
                       coalesce((SELECT string_agg(gp.product, ',' ORDER BY gp.product)
                                 FROM torg_perk_group_products gp WHERE gp.group_id = g.id), '') AS own,
                       coalesce((SELECT string_agg(DISTINCT pp.product, ',' ORDER BY pp.product)
                                 FROM torg_perk p JOIN torg_perk_products pp ON pp.perk_id = p.id
                                 WHERE p.perk_group = lower(g.name)), '') AS perks,
                       (SELECT count(*) FROM torg_perk p WHERE p.perk_group = lower(g.name)) AS members
                FROM torg_perk_group g
                """);

        assertThat(groups).hasSize(4).allSatisfy(group -> {
            assertThat(group.get("own")).as("products of %s", group.get("name")).isEqualTo(group.get("perks"));
            assertThat(((Number) group.get("members")).intValue()).as("perks of %s", group.get("name")).isPositive();
        });
    }

    @Test
    void listsHoldFreeAndGatedMembers() {
        assertThat(count("""
                SELECT count(*) FROM torg_spell_list_entries e JOIN torg_spell_list l ON l.id = e.list_id
                WHERE l.name = 'SYN-spell-list-Core'""")).isEqualTo(2);
        assertThat(jdbc.queryForList("""
                SELECT p.product FROM torg_spell_list l JOIN torg_spell_list_entries e ON e.list_id = l.id
                JOIN torg_spell_products p ON p.spell_id = e.spell_id
                WHERE l.name = 'SYN-spell-list-Core' ORDER BY p.product""", String.class))
                .containsExactly(CORE, AYSLE, THIRD);
    }

    @Test
    void deckCardsComeFromKnownPublicationsAndHaveTheirSyntheticAssets() {
        List<String> publications = jdbc.queryForList("SELECT codex_id FROM torg_publication", String.class);
        List<Map<String, Object>> cards = jdbc.queryForList("""
                SELECT d.slug, c.card_code, c.publication_codex_id FROM torg_deck_card c
                JOIN torg_deck d ON d.id = c.deck_id""");

        assertThat(cards).hasSize(17).allSatisfy(card -> {
            String publication = (String) card.get("publication_codex_id");
            String directory = "gated/" + publication + "/decks/" + card.get("slug") + "/";
            assertThat(publications).contains(publication);
            for (String extension : List.of("webp", "jpg")) {
                assertThat(new ClassPathResource(directory + ((String) card.get("card_code")).toLowerCase()
                        + "." + extension).exists()).as(directory + card.get("card_code")).isTrue();
                assertThat(new ClassPathResource(directory + "back." + extension).exists())
                        .as(directory + "back").isTrue();
            }
        });
        assertThat(count("SELECT count(*) FROM torg_deck d WHERE NOT EXISTS "
                + "(SELECT 1 FROM torg_deck_card c WHERE c.deck_id = d.id)")).as("a deck without cards").isOne();
    }

    @Test
    void theSyntheticCreditsArticleIsOnTheClassPath() {
        assertThat(new ClassPathResource("articles/credits.md").exists()).isTrue();
    }

    /** The shared DRM seed adds its own rows and its cleanup leaves the base data as it was. */
    @Test
    void theSharedDrmSeedAndItsCleanupLeaveTheBaseDataUnchanged() throws Exception {
        String snapshot = "SELECT (SELECT count(*) FROM torg_item) || ':' || (SELECT count(*) FROM torg_spell) || ':' "
                + "|| (SELECT count(*) FROM torg_cosm) || ':' || (SELECT count(*) FROM torg_threat)";
        String before = jdbc.queryForObject(snapshot, String.class);

        try {
            run("sql/catalog-drm-seed.sql");
            assertThat(count("SELECT count(*) FROM torg_item WHERE CAST(id AS text) LIKE 'd7a00000-%'")).isPositive();
        } finally {
            run("sql/catalog-drm-cleanup.sql");
        }

        assertThat(jdbc.queryForObject(snapshot, String.class)).isEqualTo(before);
    }

    private void run(final String script) throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            ScriptUtils.executeSqlScript(connection, new ClassPathResource(script));
        }
    }

    private int count(final String sql) {
        Integer result = jdbc.queryForObject(sql, Integer.class);
        return result == null ? 0 : result;
    }
}
