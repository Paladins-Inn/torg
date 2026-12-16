/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex;

import de.paladinsinn.torg.codex.api.observability.CatalogUsageObservabilityAdapter;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * List detail pages with the member table against the synthetic DRM seed (spec "List View Design", package 2;
 * ADR-019, ADR-021): each request, also each htmx table update, counts one view of the list, and the member table
 * shows only the members the caller may read.
 */
@Import(de.paladinsinn.torg.codex.TestcontainersConfiguration.class)
@SpringBootTest
@Sql(scripts = "/sql/catalog-drm-seed.sql", executionPhase = BEFORE_TEST_CLASS)
@Sql(scripts = "/sql/catalog-drm-cleanup.sql", executionPhase = AFTER_TEST_CLASS)
class ListDetailPageTest {

    private static final String LIST = "/spell-lists/drm-spell-list-core";
    private static final String LIST_BY_ID = "/spell-lists/d7a00000-000c-4000-8000-000000000001";
    private static final RequestPostProcessor AYSLE_OWNER = user("list-detail-aysle-owner")
            .authorities(List.of(new SimpleGrantedAuthority("ROLE_sourcebook-aysle")));

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private MeterRegistry meterRegistry;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(springSecurity())
                .build();
    }

    @Test
    void everyPageAndTableRequestCountsOneViewOfTheList() throws Exception {
        double before = counterValue(CatalogUsageObservabilityAdapter.FAMILY_GROUPING_COUNTER);

        mockMvc.perform(get(LIST)).andExpect(status().isOk());
        mockMvc.perform(htmx(get(LIST).param("sort", "name").param("dir", "desc"))).andExpect(status().isOk());
        mockMvc.perform(htmx(get(LIST).param("q", "DRM"))).andExpect(status().isOk());

        assertThat(counterValue(CatalogUsageObservabilityAdapter.FAMILY_GROUPING_COUNTER)).isEqualTo(before + 3.0);
    }

    @Test
    void htmxTableUpdateShowsOnlyTheMembersTheCallerMayRead() throws Exception {
        MockHttpServletResponse anonymousResponse = mockMvc.perform(htmx(get(LIST)))
                .andExpect(status().isOk())
                .andReturn().getResponse();
        String anonymous = anonymousResponse.getContentAsString();
        String owner = mockMvc.perform(htmx(get(LIST)).with(AYSLE_OWNER))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(anonymous).doesNotContain("<!DOCTYPE html>", "DRM-CORE-PASSAGE")
                .contains(">DRM-spell-Core</a>")
                .doesNotContain("DRM-spell-Aysle", "DRM-spell-Third", "DRM-spell-Unassigned");
        assertThat(owner).contains(">DRM-spell-Core</a>", ">DRM-spell-Aysle</a>")
                .doesNotContain("DRM-spell-Third", "DRM-spell-Unassigned");
        assertThat(owner).isNotEqualTo(anonymous);
        assertThat(anonymousResponse.getHeaders(HttpHeaders.VARY)).anyMatch(value -> value.contains("HX-Request"));
    }

    @Test
    void membersStartSortedByNameAndTheTableStateStaysOnTheDetailUrl() throws Exception {
        String ascending = mockMvc.perform(get(LIST).with(AYSLE_OWNER))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String descending = mockMvc.perform(get(LIST).param("sort", "name").param("dir", "desc").with(AYSLE_OWNER))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(ascending.indexOf(">DRM-spell-Aysle</a>")).isPositive()
                .isLessThan(ascending.indexOf(">DRM-spell-Core</a>"));
        assertThat(descending.indexOf(">DRM-spell-Core</a>")).isPositive()
                .isLessThan(descending.indexOf(">DRM-spell-Aysle</a>"));
        assertThat(ascending).contains("id=\"member-table-heading\"", "action=\"" + LIST + "\"",
                "href=\"" + LIST + "?sort=name&amp;dir=desc\"");
    }

    @Test
    void slugAndIdRenderTheSameTableState() throws Exception {
        String bySlug = mockMvc.perform(get(LIST).param("sort", "name").param("dir", "desc"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String byId = mockMvc.perform(get(LIST_BY_ID).param("sort", "name").param("dir", "desc"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(bySlug).isEqualTo(byId);
    }

    @Test
    void aliasRedirectKeepsTheTableState() throws Exception {
        mockMvc.perform(get("/perk-groups/drm-group-core").param("sort", "name").param("dir", "desc"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/groups/drm-group-core?sort=name&dir=desc"));
    }

    @Test
    void entryOfAnAreaWithoutMembersDoesNotVaryByHtmx() throws Exception {
        MockHttpServletResponse response = mockMvc.perform(get("/spells/drm-spell-core"))
                .andExpect(status().isOk())
                .andReturn().getResponse();

        assertThat(response.getHeaders(HttpHeaders.VARY)).noneMatch(value -> value.contains("HX-Request"));
    }

    private static MockHttpServletRequestBuilder htmx(final MockHttpServletRequestBuilder request) {
        return request.header("HX-Request", "true").header("HX-Target", "catalog-results");
    }

    private double counterValue(final String name) {
        Counter counter = meterRegistry.find(name).counter();
        return counter == null ? 0.0 : counter.count();
    }
}
