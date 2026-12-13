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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Guards the ADR-029 follow-up accessibility fixes (A11Y-01 status region, A11Y-02
 * {@code aria-sort}, A11Y-08 focus-visible ring): a persistent catalog status region, semantic
 * sort state on the active table header, and a background-independent focus ring.
 */
@Import(de.paladinsinn.torg.codex.TestcontainersConfiguration.class)
@SpringBootTest
class CatalogAccessibilityTest {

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
    void categoryPageRendersPersistentStatusRegionOutsideSwapTarget() throws Exception {
        String html = mockMvc.perform(get("/spells"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(html).contains(
                "id=\"catalog-status\"",
                "role=\"status\"",
                "aria-live=\"polite\"",
                "aria-atomic=\"true\"");

        int statusIdx = html.indexOf("id=\"catalog-status\"");
        int resultsIdx = html.indexOf("id=\"catalog-results\"");
        assertThat(statusIdx).isGreaterThan(0).isLessThan(resultsIdx);
    }

    @Test
    void categoryResultsCarryDataAnnounceForBothPopulatedAndEmptyStates() throws Exception {
        String populatedHtml = mockMvc.perform(get("/spells"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(populatedHtml).contains("data-announce=\"Showing ", " accessible spells.\"");

        String emptyHtml = mockMvc.perform(get("/spells").param("q", "zzzzz-no-such-spell"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(emptyHtml)
                .contains("data-announce=\"No matching entries found for the selected criteria.\"")
                .contains("No matching entries found for the selected criteria.");
    }

    @Test
    void exactlyOneHeaderExposesTheActiveSortDirectionOthersAreNone() throws Exception {
        String html = mockMvc.perform(get("/spells"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        int theadStart = html.indexOf("<thead>");
        int theadEnd = html.indexOf("</thead>");
        String theadHtml = html.substring(theadStart, theadEnd);

        long activeCount = theadHtml.lines()
                .filter(l -> l.contains("aria-sort=\"ascending\"") || l.contains("aria-sort=\"descending\""))
                .count();
        assertThat(activeCount).as("exactly one header exposes the active sort direction").isEqualTo(1);
        assertThat(theadHtml).contains("aria-sort=\"ascending\"", "aria-sort=\"none\"");
    }

    @Test
    void sortingDescendingFlipsAriaSortOnTheHtmxFragment() throws Exception {
        String html = mockMvc.perform(get("/spells").param("sort", "name").param("dir", "desc"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(html).contains("aria-sort=\"descending\"").doesNotContain("aria-sort=\"ascending\"");
    }

    @Test
    void readerThemeDefinesABackgroundIndependentFocusVisibleRing() throws Exception {
        String css = mockMvc.perform(get("/themes/codex/codex.css"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(css).contains(
                ".codex-reader-theme :focus-visible",
                "outline: 3px solid #ffffff",
                "box-shadow: 0 0 0 5px rgba(0, 0, 0, 0.85)");
    }
}
