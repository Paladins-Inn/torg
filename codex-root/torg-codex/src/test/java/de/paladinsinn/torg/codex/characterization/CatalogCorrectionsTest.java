/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.characterization;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.json.JsonParserFactory;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * Cross-publication catalog corrections (ADR-037, changesets {@code 2026-12-15-003..009-migrate}): catalog ids are
 * unique across all entity tables, reprints are assigned to the reprinting publications (ADR-019: readable by their
 * owners), a book that prints a threat with other values carries its own version, ranged weapons carry their damage,
 * vehicle weaponry points to existing items, threats carry their equipment and perks (as entity references), typos are
 * fixed without changing slugs, and the entries found by the PDF analysis are present. Runs only where the proprietary
 * catalog data is present.
 */
@Import(de.paladinsinn.torg.codex.TestcontainersConfiguration.class)
@SpringBootTest
class CatalogCorrectionsTest {

    private static final List<String> ENTITY_TABLES = List.of("perk", "perk_group", "spell", "spell_list", "miracle",
            "miracle_list", "power", "power_list", "item", "threat", "vehicle", "shard", "race", "cosm");

    /** Id formerly shared by the perk and the spell "Whirlwind"; the spell keeps it. */
    private static final String WHIRLWIND_SPELL = "da451541-0976-4179-af0b-4b1462d7e9f2";
    /** New id of the perk "Whirlwind" (uuid5, catalog-corrections-001). */
    private static final String WHIRLWIND_PERK = "b7ee1192-43d9-51dd-a6b7-446353dec502";
    /** Threat "Barghest" (Aysle Sourcebook), reprinted unchanged in the Infiniverse title Caldera. */
    private static final String BARGHEST = "e731dc07-1806-4e89-827d-f3278c2d2132";
    private static final String CALDERA = "infiniverse-jay-rutley-caldera";
    /** Threat "Kanawa Defense Bot" (Delphi Missions: Cyberpapacy); its equipment was dropped by the original import. */
    private static final String KANAWA_DEFENSE_BOT = "a77f0c36-b535-4498-8c9e-e33e8e260c3a";

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        ProprietaryCatalogData.assumePresent();
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(springSecurity())
                .build();
    }

    @Test
    void idsAreUniqueAcrossAllEntityTables() {
        String union = String.join(" UNION ALL ", ENTITY_TABLES.stream()
                .map(table -> "SELECT id FROM torg_" + table).toList());

        Integer shared = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM (SELECT id FROM (" + union + ") ids GROUP BY id HAVING count(*) > 1) x",
                Integer.class);

        assertThat(shared).isZero();
    }

    @Test
    void reKeyedPerkKeepsItsDataAndTheSpellKeepsTheOldId() {
        assertThat(jdbcTemplate.queryForList("SELECT name FROM torg_perk WHERE id = ?::uuid", String.class,
                WHIRLWIND_PERK)).containsExactly("Whirlwind");
        assertThat(jdbcTemplate.queryForList("SELECT product FROM torg_perk_products WHERE perk_id = ?::uuid",
                String.class, WHIRLWIND_PERK)).contains("core-rulebook", "sourcebook-pan-pacifica");
        assertThat(jdbcTemplate.queryForList("SELECT name FROM torg_perk WHERE id = ?::uuid", String.class,
                WHIRLWIND_SPELL)).isEmpty();
        assertThat(jdbcTemplate.queryForList("SELECT name FROM torg_spell WHERE id = ?::uuid", String.class,
                WHIRLWIND_SPELL)).containsExactly("Whirlwind");
    }

    @Test
    void reprintIsReadableByOwnersOfTheReprintingPublicationOnly() throws Exception {
        RequestPostProcessor calderaOwner = user("caldera-owner")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_" + CALDERA)));

        MockHttpServletResponse anonymous = mockMvc.perform(get("/api/threats/" + BARGHEST)).andReturn().getResponse();
        MockHttpServletResponse owner = mockMvc.perform(get("/api/threats/" + BARGHEST).with(calderaOwner))
                .andReturn().getResponse();

        assertThat(anonymous.getStatus()).isEqualTo(403);
        assertThat(json(anonymous)).doesNotContainKey("strength");
        assertThat(owner.getStatus()).isEqualTo(200);
        assertThat(json(owner)).containsEntry("name", "Barghest");
        assertThat(String.valueOf(json(owner).get("strength"))).isNotBlank();
        assertThat(owner.getContentAsString()).isNotEqualTo(anonymous.getContentAsString());
    }

    @Test
    void vehicleWeaponryPointsToExistingItemsExceptTheDocumentedOnes() {
        Integer dangling = jdbcTemplate.queryForObject("SELECT count(*) FROM torg_vehicle_weaponry w "
                + "LEFT JOIN torg_item i ON i.id = w.weapon_id WHERE i.id IS NULL", Integer.class);
        List<String> schoonerWeapons = jdbcTemplate.queryForList("SELECT i.name FROM torg_vehicle_weaponry w "
                + "JOIN torg_vehicle v ON v.id = w.vehicle_id JOIN torg_item i ON i.id = w.weapon_id "
                + "WHERE v.name = 'Ayslish Schooner'", String.class);

        // 12 weapons of the source data have no catalog item (listed in catalog-corrections-004)
        assertThat(dangling).isEqualTo(12);
        assertThat(schoonerWeapons).containsExactly("Ayslish Cannon");
    }

    @ParameterizedTest
    @CsvSource({"Glock 9mm, 13", "Ion Shuriken, +2", "Elf Longbow, 13"})
    void weaponsShowTheirDamage(String name, String damage) throws Exception {
        Map<String, Object> weapon = jdbcTemplate.queryForMap(
                "SELECT i.id::text AS id, min(p.product) AS product FROM torg_item i "
                        + "JOIN torg_item_products p ON p.item_id = i.id WHERE i.name = ? GROUP BY i.id", name);
        RequestPostProcessor owner = user("weapon-owner")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_" + weapon.get("product"))));

        MockHttpServletResponse response = mockMvc.perform(get("/api/items/" + weapon.get("id")).with(owner))
                .andReturn().getResponse();

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(json(response)).containsEntry("bonus", damage);
    }

    @ParameterizedTest
    @ValueSource(strings = {"FIREARM", "HEAVY_WEAPON", "ENERGY_WEAPON"})
    void noRangedWeaponLacksItsDamage(String type) {
        Integer withoutDamage = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM torg_item WHERE type = ? AND coalesce(bonus, '') = ''", Integer.class, type);

        assertThat(withoutDamage).isZero();
    }

    @ParameterizedTest
    @CsvSource({"torg_threat, Scarab Swarm, campaign-the-fires-of-ra",
            "torg_threat, Sean Molloy (Day One), delphi-missions-day-one",
            "torg_threat, Gold Leopard, delphi-missions-death-of-the-mystery-men",
            "torg_threat, Oni, sourcebook-pan-pacifica",
            "torg_shard, Sir Gregory's Crucifix, campaign-a-trifling-matter",
            "torg_threat, GL!TCH, sourcebook-pan-pacifica",
            "torg_threat, Gospog of the 2nd Planting (Aysle), infiniverse-jay-rutley-caldera",
            "torg_perk, Beast Whisperer, delphi-missions-death-of-the-mystery-men",
            "torg_item, Power Dagger, core-rulebook",
            "torg_item, Primitive Bow, delphi-missions-day-one",
            "torg_miracle, Pass Without Trace, sourcebook-pan-pacifica",
            "torg_threat, Ganger, campaign-unhallowed-data",
            "torg_threat, Jiangshi, delphi-missions-pan-pacifica"})
    void entriesFoundInThePdfsArePresent(String table, String name, String product) {
        String fk = table.substring("torg_".length()) + "_id";

        List<String> products = jdbcTemplate.queryForList("SELECT p.product FROM " + table + " e JOIN " + table
                + "_products p ON p." + fk + " = e.id WHERE e.name = ?", String.class, name);

        assertThat(products).contains(product);
    }

    @ParameterizedTest
    @CsvSource({"TSE Assault Drone, TSE Assault Drone (RoP), campaign-relics-of-power-redux",
            "Booster Dog, Booster Dog (RoP), campaign-relics-of-power-redux",
            "Knight, Knight (Revenge of the Carredon), campaign-revenge-of-the-carredon",
            "Skeleton, Skeleton (Caldera), infiniverse-jay-rutley-caldera",
            "Kanawa Defense Bot, Briefcase Bot, sourcebook-pan-pacifica"})
    void aBookPrintingOtherValuesCarriesItsOwnVersion(String original, String version, String product) {
        String sql = "SELECT p.product FROM torg_threat t JOIN torg_threat_products p ON p.threat_id = t.id "
                + "WHERE t.name = ?";

        assertThat(jdbcTemplate.queryForList(sql, String.class, version)).containsExactly(product);
        assertThat(jdbcTemplate.queryForList(sql, String.class, original)).isNotEmpty().doesNotContain(product);
    }

    @ParameterizedTest
    @CsvSource({"torg_spell, Bolster Will, bolster-wil",
            "torg_item, Bazooka, bazoka",
            "torg_item, Poison Antidote, poison-of-antidote",
            "torg_vehicle, Hot Air Balloon, oon",
            "torg_threat, Cybergoyle, cygoyle",
            "torg_threat, 'Gospog of the 2nd Planting (Akasha, Lorbaat)', gospog-of-the-2nd-planting-akasha-loorbat"})
    void fixedTyposKeepTheLegacySlug(String table, String name, String slugSeed) {
        assertThat(jdbcTemplate.queryForList("SELECT slug_seed FROM " + table + " WHERE name = ?", String.class, name))
                .containsExactly(slugSeed);
    }

    @ParameterizedTest
    @CsvSource({"Primitive Bow, sourcebook-living-land", "GWI Ehud Dagger, core-rulebook"})
    void itemIsNoLongerAssignedToABookThatDoesNotPrintIt(String name, String product) {
        assertThat(jdbcTemplate.queryForList("SELECT p.product FROM torg_item i JOIN torg_item_products p "
                + "ON p.item_id = i.id WHERE i.name = ?", String.class, name)).isNotEmpty().doesNotContain(product);
    }

    @Test
    void subtitlesAreSpelledAsPrinted() {
        assertThat(jdbcTemplate.queryForList("SELECT DISTINCT sub_name FROM torg_threat WHERE name LIKE 'Rama Tut (%)' "
                + "AND name <> 'Rama Tut (Death of the Mystery Men)'", String.class))
                .containsExactly("the Pulp Sorcerer");
        assertThat(jdbcTemplate.queryForList("SELECT DISTINCT sub_name FROM torg_threat WHERE name LIKE 'Quinn Sebastian%'",
                String.class)).containsExactly("the Mercenary Commander");
    }

    @Test
    void perksOfThreatsAreEntityReferences() {
        Integer bareSlugs = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM torg_threat_perks WHERE perk_id ~ '^[a-z0-9-]+$'", Integer.class);

        assertThat(bareSlugs).isZero();
        assertThat(jdbcTemplate.queryForList("SELECT k.perk_id FROM torg_threat t JOIN torg_threat_perks k "
                + "ON k.threat_id = t.id WHERE t.name = 'Gold Leopard'", String.class))
                .contains("<perk:beast-whisperer>");
    }

    @Test
    void restoredEquipmentIsReadableByOwnersOnly() throws Exception {
        RequestPostProcessor owner = user("cyberpapacy-owner")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_delphi-missions-cyberpapacy")));

        MockHttpServletResponse anonymous = mockMvc.perform(get("/api/threats/" + KANAWA_DEFENSE_BOT))
                .andReturn().getResponse();
        MockHttpServletResponse reader = mockMvc.perform(get("/api/threats/" + KANAWA_DEFENSE_BOT).with(owner))
                .andReturn().getResponse();

        assertThat(anonymous.getStatus()).isEqualTo(403);
        assertThat(anonymous.getContentAsString()).doesNotContain("SC Kyogo T11");
        assertThat(reader.getStatus()).isEqualTo(200);
        assertThat(String.valueOf(json(reader).get("equipment"))).contains("SC Kyogo T11");
    }

    @Test
    void cosmSpecificGospogIsAssignedToTheReprintingCampaign() {
        assertThat(jdbcTemplate.queryForList("SELECT p.product FROM torg_threat t JOIN torg_threat_products p "
                + "ON p.threat_id = t.id WHERE t.name = 'Gospog of the 3rd Planting (Orrorsh)'", String.class))
                .contains("campaign-a-trifling-matter");
    }

    @Test
    void renamedThreatKeepsItsLegacySlug() {
        Map<String, Object> threat = jdbcTemplate.queryForMap(
                "SELECT name, slug_seed FROM torg_threat WHERE id = 'e08466db-974d-48e6-9a1f-3cc4da0c51e1'::uuid");

        assertThat(threat).containsEntry("name", "Dr. Lazarus Polyphebo").containsEntry("slug_seed", "fr-lazarus-polyphebo");
    }

    private static Map<String, Object> json(MockHttpServletResponse response) throws Exception {
        return JsonParserFactory.getJsonParser().parseMap(response.getContentAsString());
    }
}
