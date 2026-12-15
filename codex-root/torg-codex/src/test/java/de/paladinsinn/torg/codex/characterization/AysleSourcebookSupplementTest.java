/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.characterization;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.json.JsonParserFactory;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * Supplement and data fix of the "Aysle Sourcebook" (ADR-037, changesets {@code sourcebook-aysle-001} and
 * {@code sourcebook-aysle-002}): the named scrolls of the Magic Scrolls table are gated by
 * {@code sourcebook-aysle} (ADR-019, constitution Principle V), the Aysle spell and miracle lists resolve every
 * entry, and the Living Land shards no longer belong to the Aysle sourcebook. Runs only where the proprietary
 * catalog data and the Aysle supplement are present.
 */
@Import(de.paladinsinn.torg.codex.TestcontainersConfiguration.class)
@SpringBootTest
class AysleSourcebookSupplementTest {

    private static final String SUPPLEMENT_CHANGELOG = "db/load/sourcebook-aysle/sourcebook-aysle.yaml";
    private static final String PRODUCT = "sourcebook-aysle";

    /** Scroll of Alarm, loaded by {@code sourcebook-aysle-001} (deterministic uuid5 id). */
    private static final String SCROLL_OF_ALARM = "666feddb-40e3-58a1-aa4c-02ef313262b6";
    /** Spell list "Cantrips" (Aysle Sourcebook p. 36). */
    private static final String CANTRIPS = "ea8e2648-7ba9-408c-b9cc-21f35f1b1391";
    /** Eternity Shard "The Liberty Bell" (Living Land Sourcebook). */
    private static final String LIBERTY_BELL = "9bfdb51e-98d2-4731-957b-5426a4c76cac";

    private static final RequestPostProcessor AYSLE_OWNER = user("aysle-owner")
            .authorities(List.of(new SimpleGrantedAuthority("ROLE_" + PRODUCT)));

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        ProprietaryCatalogData.assumePresent();
        assumeTrue(getClass().getClassLoader().getResource(SUPPLEMENT_CHANGELOG) != null,
                "Aysle supplement (" + SUPPLEMENT_CHANGELOG + ") is not available");
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(springSecurity())
                .build();
    }

    @Test
    void scrollDetailDiffersBetweenAnonymousCallersAndOwners() throws Exception {
        MockHttpServletResponse anonymous = perform(get("/api/items/" + SCROLL_OF_ALARM));
        MockHttpServletResponse owned = perform(get("/api/items/" + SCROLL_OF_ALARM).with(AYSLE_OWNER));

        assertThat(anonymous.getStatus()).isEqualTo(403);
        assertThat(json(anonymous)).doesNotContainKey("text");
        assertThat(owned.getStatus()).isEqualTo(200);
        assertThat(json(owned)).containsEntry("name", "Scroll of Alarm");
        assertThat(String.valueOf(json(owned).get("text"))).contains("The scroll fades after one use.");
        assertThat(owned.getContentAsString()).isNotEqualTo(anonymous.getContentAsString());
    }

    @Test
    void scrollListsContainTheScrollOnlyForOwners() throws Exception {
        assertThat(listIds(get("/api/items"))).doesNotContain(SCROLL_OF_ALARM);
        assertThat(listIds(get("/api/items").with(AYSLE_OWNER))).contains(SCROLL_OF_ALARM);
    }

    @Test
    void allEighteenNamedScrollsBelongToTheAysleSourcebook() {
        Integer scrolls = jdbcTemplate.queryForObject("""
                SELECT count(*) FROM torg_item i JOIN torg_item_products p ON p.item_id = i.id
                WHERE i.name LIKE 'Scroll of %' AND p.product = ?""", Integer.class, PRODUCT);

        // 18 loaded by sourcebook-aysle-001 plus Scroll of Sharpness from the original load
        assertThat(scrolls).isEqualTo(19);
    }

    @ParameterizedTest
    @ValueSource(strings = {"spell", "miracle"})
    void aysleListEntriesAllResolve(String kind) {
        Integer dangling = jdbcTemplate.queryForObject("""
                SELECT count(*) FROM torg_%1$s_list_entries e
                JOIN torg_%1$s_list_products p ON p.list_id = e.list_id
                LEFT JOIN torg_%1$s s ON s.id = e.%1$s_id
                WHERE p.product = ? AND s.id IS NULL""".formatted(kind), Integer.class, PRODUCT);

        assertThat(dangling).isZero();
    }

    @Test
    void cantripsListShowsAllSixteenCantrips() throws Exception {
        MockHttpServletResponse owned = perform(get("/api/spell-lists/" + CANTRIPS).with(AYSLE_OWNER));

        assertThat(owned.getStatus()).isEqualTo(200);
        assertThat((List<?>) json(owned).get("spells")).hasSize(16).doesNotHaveDuplicates();
    }

    @Test
    void livingLandShardRequiresTheLivingLandSourcebook() {
        List<String> products = jdbcTemplate.queryForList(
                "SELECT product FROM torg_shard_products WHERE shard_id = ?::uuid", String.class, LIBERTY_BELL);

        assertThat(products).containsExactly("sourcebook-living-land");
    }

    private MockHttpServletResponse perform(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request).andReturn().getResponse();
    }

    private List<String> listIds(MockHttpServletRequestBuilder request) throws Exception {
        MockHttpServletResponse response = perform(request);
        assertThat(response.getStatus()).isEqualTo(200);
        return JsonParserFactory.getJsonParser().parseList(response.getContentAsString()).stream()
                .map(entry -> String.valueOf(((Map<?, ?>) entry).get("id")))
                .toList();
    }

    private static Map<String, Object> json(MockHttpServletResponse response) throws Exception {
        return JsonParserFactory.getJsonParser().parseMap(response.getContentAsString());
    }
}
