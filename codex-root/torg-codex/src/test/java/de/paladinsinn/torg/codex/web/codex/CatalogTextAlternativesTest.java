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
 * The text alternatives and the structure of the reader pages on the synthetic data of {@code codex-data-test}: flag
 * cells and clearance letters have a hidden text (A11Y-26), facet check boxes are grouped by a fieldset (A11Y-27), the
 * DriveThruRPG links name their publication and the new tab (A11Y-28), and the catalog results carry stable focus
 * targets for the HTMX swaps (A11Y-18) and report their failures themselves (A11Y-19).
 */
@Import(de.paladinsinn.torg.codex.TestcontainersConfiguration.class)
@SpringBootTest
class CatalogTextAlternativesTest {
    private static final String NEW_TAB = " (opens in a new tab)";

    @Autowired
    private WebApplicationContext webApplicationContext;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).apply(springSecurity()).build();
    }

    @Test
    void flagCellsAndClearanceLettersHaveAHiddenText() throws Exception {
        String races = page("/races");
        String spells = page("/spells");

        assertThat(races).contains("<i class=\"bi bi-check-lg\" aria-hidden=\"true\"></i>"
                + "<span class=\"visually-hidden\">Yes</span>");
        assertThat(spells).contains("<span class=\"badge text-bg-dark clearance-badge\"><span aria-hidden=\"true\">α"
                + "</span><span class=\"visually-hidden\">Alpha</span></span>");
    }

    @Test
    void theDetailPageNamesTheClearanceNextToItsLetter() throws Exception {
        String spells = page("/spells");
        int name = spells.indexOf(">SYN-spell-Core</a>");
        int link = spells.lastIndexOf("href=\"", name) + "href=\"".length();
        String path = spells.substring(link, spells.indexOf('"', link));

        assertThat(page(path)).containsPattern("<span\\s+aria-hidden=\"true\">α</span><span class=\"visually-hidden\">"
                + "Clearance Alpha</span>");
    }

    @Test
    void facetCheckBoxesAreGroupedByAFieldsetWithALegend() throws Exception {
        assertThat(page("/spells")).contains("<fieldset class=\"col-12 col-md-6\" data-facet=\"clearance\">",
                "<legend class=\"small fw-semibold mb-1\">Clearance</legend>");
    }

    @Test
    void theDriveThruRpgLinksNameTheirPublicationAndTheNewTab() throws Exception {
        assertThat(page("/publications")).containsPattern("DriveThruRPG<span\\s+class=\"visually-hidden\">: SYN Core Rules"
                + " \\(opens in a new tab\\)</span>");
        assertThat(page("/login")).contains("DriveThruRPG Account Settings<span class=\"visually-hidden\">" + NEW_TAB
                + "</span>");
    }

    @Test
    void theResultsCarryFocusTargetsAndReportTheirFailures() throws Exception {
        String html = page("/spells");

        assertThat(html).contains("<div id=\"catalog-results\" data-reports-failures data-announces-itself>",
                "<span id=\"catalog-summary\" tabindex=\"-1\" data-catalog-focus>",
                "id=\"catalog-sort-name\"", "codex-sort-icon\" aria-hidden=\"true\"")
                .doesNotContain("opacity-50");
    }

    private String page(final String path) throws Exception {
        return mockMvc.perform(get(path)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }
}
