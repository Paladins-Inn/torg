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
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.AFTER_TEST_CLASS;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.BEFORE_TEST_CLASS;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end MockMvc tests of the collapsible catalog filter panel (ADR-020, ADR-021): the native
 * {@code <details>} disclosure on full pages and the out-of-band count badge of htmx result updates.
 */
@Import(de.paladinsinn.torg.codex.TestcontainersConfiguration.class)
@SpringBootTest
@Sql(scripts = "/sql/catalog-drm-seed.sql", executionPhase = BEFORE_TEST_CLASS)
@Sql(scripts = "/sql/catalog-drm-cleanup.sql", executionPhase = AFTER_TEST_CLASS)
class CatalogFilterPanelTest {

    private static final String COUNT_ID = "id=\"catalog-filter-count\"";
    /** Cosm of the DRM seed; every known cosm is a facet option, also for anonymous readers. */
    private static final String COSM = "drm-cosm";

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
    void fullPageWithoutFiltersRendersAClosedDisclosureWithOneHiddenBadge() throws Exception {
        String html = render(get("/perks"));

        assertThat(html).contains("id=\"catalog-filter-form\"", "id=\"filter-q\"",
                "<details id=\"catalog-filter-facets\"");
        assertThat(detailsTag(html)).doesNotContain(" open");
        assertThat(occurrences(html, COUNT_ID)).isEqualTo(1);
        assertThat(html).doesNotContain("hx-swap-oob");
        assertThat(html.indexOf("data-facet=\"clearance\"")).isPositive()
                .isLessThan(html.indexOf("data-facet=\"cosm\""));
    }

    @Test
    void fullPageWithSelectedClearanceOpensTheDisclosure() throws Exception {
        String html = render(get("/perks").param("clearance", "alpha"));

        assertThat(detailsTag(html)).contains(" open");
        assertThat(occurrences(html, COUNT_ID)).isEqualTo(1);
        assertThat(badge(html)).contains(">1<").doesNotContain(" hidden");
    }

    @Test
    void fullPageWithSelectedCosmOpensTheDisclosure() throws Exception {
        String html = render(get("/perks").param("cosm", COSM));

        assertThat(detailsTag(html)).contains(" open");
        assertThat(badge(html)).contains(">1<");
    }

    @Test
    void htmxResultUpdateDeliversTheBadgeOutOfBand() throws Exception {
        String fragment = render(get("/perks")
                .param("cosm", COSM)
                .param("clearance", "alpha")
                .param("q", "zz-search-text-does-not-count")
                .header("HX-Request", "true")
                .header("HX-Target", "catalog-results"));

        assertThat(fragment).doesNotContain("<!DOCTYPE html>", "<form", "<details");
        assertThat(occurrences(fragment, COUNT_ID)).isEqualTo(1);
        assertThat(badge(fragment)).contains("hx-swap-oob=\"true\"", ">2<");
    }

    @Test
    void htmxRequestForAnotherTargetRendersTheFullPage() throws Exception {
        String html = render(get("/perks").header("HX-Request", "true"));

        assertThat(html).contains("<!DOCTYPE html>").doesNotContain("hx-swap-oob");
        assertThat(occurrences(html, COUNT_ID)).isEqualTo(1);
    }

    private String render(final MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private static String detailsTag(final String html) {
        int start = html.indexOf("<details");
        assertThat(start).as("details element").isGreaterThanOrEqualTo(0);
        return html.substring(start, html.indexOf('>', start) + 1);
    }

    private static String badge(final String html) {
        int start = html.indexOf("<span " + COUNT_ID);
        assertThat(start).as("count badge").isGreaterThanOrEqualTo(0);
        return html.substring(start, html.indexOf("</span></span>", start));
    }

    private static int occurrences(final String html, final String needle) {
        int count = 0;
        for (int i = html.indexOf(needle); i >= 0; i = html.indexOf(needle, i + 1)) {
            count++;
        }
        return count;
    }
}
