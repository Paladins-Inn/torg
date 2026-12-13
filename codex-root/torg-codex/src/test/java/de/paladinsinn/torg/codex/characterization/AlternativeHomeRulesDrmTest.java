/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.characterization;

import org.junit.jupiter.api.BeforeEach;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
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
 * Product-ownership DRM of the per-publication data load "Torg Alternatives" (ADR-019, ADR-037,
 * constitution Principle V test-adequacy rule): its perks and threats are readable only by owners of
 * {@code infiniverse-alternatives-home-rules}. Runs only where the proprietary catalog data is present.
 */
@Import(de.paladinsinn.torg.codex.TestcontainersConfiguration.class)
@SpringBootTest
class AlternativeHomeRulesDrmTest {

    private static final String PRODUCT = "infiniverse-alternatives-home-rules";

    private static final RequestPostProcessor OWNER = user("alternatives-owner")
            .authorities(List.of(new SimpleGrantedAuthority("ROLE_" + PRODUCT)));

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

    @ParameterizedTest
    @CsvSource({"perks, torg_perk_products, perk_id", "threats, torg_threat_products, threat_id"})
    void detailDiffersBetweenAnonymousCallersAndOwners(String collection, String table, String owner) throws Exception {
        String id = entryId(table, owner);

        MockHttpServletResponse anonymous = perform(get("/api/" + collection + "/" + id));
        MockHttpServletResponse owned = perform(get("/api/" + collection + "/" + id).with(OWNER));

        assertThat(anonymous.getStatus()).isEqualTo(403);
        assertThat(json(anonymous)).doesNotContainKey("text");
        assertThat(json(anonymous).get("requiredProducts")).isEqualTo(List.of(Map.of(
                "codexId", PRODUCT,
                "publication", Map.of("id", publicationId(), "title", "Torg Alternatives"))));
        assertThat(owned.getStatus()).isEqualTo(200);
        assertThat(json(owned)).containsEntry("id", id);
        assertThat(String.valueOf(json(owned).get("text"))).isNotBlank();
        assertThat(owned.getContentAsString()).isNotEqualTo(anonymous.getContentAsString());
    }

    @ParameterizedTest
    @CsvSource({"perks, torg_perk_products, perk_id", "threats, torg_threat_products, threat_id"})
    void listsContainTheEntriesOnlyForOwners(String collection, String table, String owner) throws Exception {
        String id = entryId(table, owner);

        assertThat(listIds(get("/api/" + collection))).doesNotContain(id);
        assertThat(listIds(get("/api/" + collection).with(OWNER))).contains(id);
    }

    private String entryId(String table, String owner) {
        return jdbcTemplate.queryForObject(
                "SELECT " + owner + "::text FROM " + table + " WHERE product = ? ORDER BY 1 LIMIT 1",
                String.class, PRODUCT);
    }

    private String publicationId() {
        return jdbcTemplate.queryForObject(
                "SELECT id::text FROM torg_publication WHERE codex_id = ?", String.class, PRODUCT);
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
