/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.characterization;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * Publications created on 2026-12-15 (ADR-037, one changeset {@code <codex-id>-001} per publication): each exists with
 * its DriveThruRPG products and cover image, its new entries are readable by its owners only (ADR-019), reprints of
 * existing entries carry the new publication, a stat block printed in two of the books is one entry, and the
 * supplement of the Nile Empire Digital Only Set repairs the members of the religions' miracle lists. Runs only where
 * the proprietary catalog data and these loads are present.
 */
@Import(de.paladinsinn.torg.codex.TestcontainersConfiguration.class)
@SpringBootTest
class NewPublicationsTest {

    private static final String SOFT_SELL_LOAD =
            "db/load/campaign-operation-soft-sell/campaign-operation-soft-sell.yaml";
    private static final String SOFT_SELL = "campaign-operation-soft-sell";
    private static final String GENCON = "delphi-missions-gencon-adventures";
    /** Threat "Li Jun", new in Operation Soft Sell (deterministic uuid5 id). */
    private static final String LI_JUN = "e8d235ca-ae86-5130-af52-96ac9a51129a";
    /** Threat "Atanakta" (Burden of Glory), reprinted in GenCon Adventures. */
    private static final String ATANAKTA = "16cbdd90-4f93-4825-974a-503e94aad7d1";

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        ProprietaryCatalogData.assumePresent();
        assumeTrue(getClass().getClassLoader().getResource(SOFT_SELL_LOAD) != null,
                "publication loads of 2026-12-15 (" + SOFT_SELL_LOAD + ") are not available");
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(springSecurity())
                .build();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "material-free-rpg-day-special | Free RPG Day Special | 215400 | 215400 429255",
            "material-session-zero | Session Zero | 424419 | 311751 403406 424419",
            "campaign-operation-soft-sell | Pan-Pacifica - Operation Soft Sell | 404586 | 404586 481412",
            "delphi-missions-pan-pacifica | Delphi Missions: Pan-Pacifica | 400618 | 400618",
            "delphi-missions-kanawa-operations | Dr. Y and the Jiangshi & Kanawa Operations | 405318 | 405318",
            "delphi-missions-gencon-adventures | GenCon Adventures | 405319 | 405319"})
    void publicationExistsWithItsDriveThruRpgProducts(String codexId, String name, int primary, String products) {
        Map<String, Object> publication = jdbcTemplate.queryForMap(
                "SELECT id, name, primary_product_id FROM torg_publication WHERE codex_id = ?", codexId);
        List<Integer> productIds = jdbcTemplate.queryForList("SELECT product_id FROM torg_publication_product_ids "
                + "WHERE publication_id = ? ORDER BY product_id", Integer.class, publication.get("id"));

        assertThat(publication).containsEntry("name", name).containsEntry("primary_product_id", primary);
        assertThat(productIds).containsExactlyElementsOf(
                Arrays.stream(products.split(" ")).map(Integer::valueOf).toList());
        assertThat(getClass().getClassLoader().getResource("static/covers/" + primary + ".webp")).isNotNull();
    }

    @Test
    void aProductOfTwoPublicationsGrantsBoth() {
        assertThat(jdbcTemplate.queryForList("SELECT p.codex_id FROM torg_publication p JOIN "
                + "torg_publication_product_ids i ON i.publication_id = p.id WHERE i.product_id = 311751", String.class))
                .containsExactlyInAnyOrder("digital-cyberpapacy", "material-session-zero");
    }

    @Test
    void newEntryIsReadableByOwnersOfItsPublicationOnly() throws Exception {
        MockHttpServletResponse anonymous = mockMvc.perform(get("/api/threats/" + LI_JUN)).andReturn().getResponse();
        MockHttpServletResponse owner = mockMvc.perform(get("/api/threats/" + LI_JUN).with(owner(SOFT_SELL)))
                .andReturn().getResponse();

        assertThat(anonymous.getStatus()).isEqualTo(403);
        assertThat(json(anonymous)).doesNotContainKey("strength");
        assertThat(owner.getStatus()).isEqualTo(200);
        assertThat(json(owner)).containsEntry("name", "Li Jun");
        assertThat(String.valueOf(json(owner).get("strength"))).isNotBlank();
        assertThat(owner.getContentAsString()).isNotEqualTo(anonymous.getContentAsString());
    }

    @Test
    void reprintIsReadableByOwnersOfTheReprintingPublication() throws Exception {
        MockHttpServletResponse anonymous = mockMvc.perform(get("/api/threats/" + ATANAKTA)).andReturn().getResponse();
        MockHttpServletResponse owner = mockMvc.perform(get("/api/threats/" + ATANAKTA).with(owner(GENCON)))
                .andReturn().getResponse();

        assertThat(anonymous.getStatus()).isEqualTo(403);
        assertThat(owner.getStatus()).isEqualTo(200);
        assertThat(json(owner)).containsEntry("name", "Atanakta");
        assertThat(owner.getContentAsString()).isNotEqualTo(anonymous.getContentAsString());
    }

    @ParameterizedTest
    @CsvSource({"R-1 Defense Robot (Operation Soft Sell)", "Metro Police"})
    void aStatBlockPrintedInTwoBooksIsOneEntry(String name) {
        assertThat(jdbcTemplate.queryForList("SELECT p.product FROM torg_threat t JOIN torg_threat_products p "
                + "ON p.threat_id = t.id WHERE t.name = ?", String.class, name))
                .containsExactlyInAnyOrder(SOFT_SELL, "delphi-missions-pan-pacifica");
    }

    @Test
    void religionsOfTheNileEmpireSetResolveEveryMiracle() {
        Integer dangling = jdbcTemplate.queryForObject("""
                SELECT count(*) FROM torg_miracle_list_entries e
                JOIN torg_miracle_list_products p ON p.list_id = e.list_id
                LEFT JOIN torg_miracle m ON m.id = e.miracle_id
                WHERE p.product = 'digital-nile-empire' AND m.id IS NULL""", Integer.class);

        assertThat(dangling).isZero();
        assertThat(jdbcTemplate.queryForList("SELECT dn_text FROM torg_miracle WHERE name = 'Captivate'",
                String.class)).containsExactly("Target's Mind or willpower");
    }

    @Test
    void psiBreakthroughListsItsPowersAndIsUnlockedByItsPerk() {
        Integer powers = jdbcTemplate.queryForObject("""
                SELECT count(*) FROM torg_power_list l JOIN torg_power_list_entries e ON e.list_id = l.id
                JOIN torg_power p ON p.id = e.power_id WHERE l.name = 'Psi Breakthrough'""", Integer.class);

        assertThat(powers).isEqualTo(22);
        assertThat(jdbcTemplate.queryForList("SELECT u.perk_slug FROM torg_power_list l JOIN "
                + "torg_power_list_unlocking_perks u ON u.list_id = l.id WHERE l.name = 'Psi Breakthrough'",
                String.class)).containsExactly("psychic-breakthrough");
    }

    private static RequestPostProcessor owner(String product) {
        return user(product + "-owner").authorities(List.of(new SimpleGrantedAuthority("ROLE_" + product)));
    }

    private static Map<String, Object> json(MockHttpServletResponse response) throws Exception {
        return JsonParserFactory.getJsonParser().parseMap(response.getContentAsString());
    }
}
