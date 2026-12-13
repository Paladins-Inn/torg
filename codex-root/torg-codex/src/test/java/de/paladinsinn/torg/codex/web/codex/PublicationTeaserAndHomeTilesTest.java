/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */


package de.paladinsinn.torg.codex.web.codex;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.AFTER_TEST_CLASS;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.BEFORE_TEST_CLASS;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Purchase teasers and the home page show the same publication tiles as the publication overview; the home page lists
 * the publications the caller does not own first and the owned (or, anonymously, free) publications second.
 */
@Import(de.paladinsinn.torg.codex.TestcontainersConfiguration.class)
@SpringBootTest
@Sql(scripts = "/sql/catalog-drm-seed.sql", executionPhase = BEFORE_TEST_CLASS)
@Sql(scripts = "/sql/catalog-drm-cleanup.sql", executionPhase = AFTER_TEST_CLASS)
class PublicationTeaserAndHomeTilesTest {

    private static final RequestPostProcessor LIVING_LAND_OWNER = user("tiles-home-living-land-owner")
            .authorities(List.of(new SimpleGrantedAuthority("ROLE_sourcebook-living-land")));
    private static final String AYSLE_GATED_COSM = "/cosms/drm-cosm-aysle";
    private static final String MISSING_HEADING = "id=\"missing-books-heading\"";
    private static final String OWNED_HEADING = "id=\"owned-books-heading\"";
    private static final String OWNED_MARKER = "publication-owned-marker";

    @Autowired
    private WebApplicationContext webApplicationContext;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(springSecurity())
                .build();
    }

    @Test
    void teaserShowsTheRequiredPublicationsAsOverviewTiles() throws Exception {
        String html = mockMvc.perform(get(AYSLE_GATED_COSM))
                .andExpect(status().isForbidden())
                .andReturn().getResponse().getContentAsString();

        String aysleTile = tileOf(html, "sourcebook-aysle");
        assertThat(aysleTile)
                .contains("publication-tile-logo-ulisses", "href=\"/publications/", "https://www.drivethrurpg.com/product/")
                .doesNotContain(OWNED_MARKER);
        assertThat(html).contains("Purchase Required", "/js/publication-thumbnails.js")
                .doesNotContain("font-monospace", "Get on DriveThruRPG", "DRM-AYSLE-OWNER-ONLY");
    }

    @Test
    void teaserShowsRequiredProductsWithoutCatalogPublicationAsPlainTile() throws Exception {
        String html = mockMvc.perform(get(AYSLE_GATED_COSM))
                .andExpect(status().isForbidden())
                .andReturn().getResponse().getContentAsString();

        String unknownTile = tileOf(html, "drm-third-product");
        assertThat(unknownTile).doesNotContain("<a ", "publication-tile-logo", OWNED_MARKER);
    }

    @Test
    void anonymousHomeListsMissingPublicationsBeforeTheFreeOnesWithoutOwnedMarkers() throws Exception {
        String html = mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(html.indexOf(MISSING_HEADING)).isPositive().isLessThan(html.indexOf(OWNED_HEADING));
        assertThat(sectionAfter(html, OWNED_HEADING)).contains("Free Publications", "publication-tile");
        assertThat(html).doesNotContain(OWNED_MARKER, "Your Publications");
    }

    @Test
    void ownerHomeListsOwnedPublicationsAfterTheMissingOnesWithOwnedMarkers() throws Exception {
        String html = mockMvc.perform(get("/").with(LIVING_LAND_OWNER))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(html.indexOf(MISSING_HEADING)).isPositive().isLessThan(html.indexOf(OWNED_HEADING));
        String owned = sectionAfter(html, OWNED_HEADING);
        assertThat(owned).contains("Your Publications", "Living Land Sourcebook", OWNED_MARKER);
        assertThat(html.substring(html.indexOf(MISSING_HEADING), html.indexOf(OWNED_HEADING)))
                .doesNotContain("Living Land Sourcebook", OWNED_MARKER);
    }

    /** Returns the tile (one {@code <div class="col">}) whose title carries the given codex id. */
    private static String tileOf(final String html, final String codexId) {
        int title = html.indexOf("id=\"pub-title-" + codexId + "\"");
        assertThat(title).as("tile of %s", codexId).isNotNegative();
        int start = html.lastIndexOf("<div class=\"col\">", title);
        int end = html.length();
        for (String boundary : List.of("<div class=\"col\">", "class=\"alert", "</section>")) {
            int found = html.indexOf(boundary, title);
            if (found >= 0 && found < end) {
                end = found;
            }
        }
        return html.substring(start, end);
    }

    private static String sectionAfter(final String html, final String headingId) {
        int start = html.indexOf(headingId);
        assertThat(start).as("section %s", headingId).isNotNegative();
        int end = html.indexOf("</section>", start);
        return html.substring(start, end);
    }
}
