/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

import de.paladinsinn.torg.cen.CenNewsData;
import de.paladinsinn.torg.cen.TestcontainersConfiguration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The button on the page of an article that opens its editing page (ADR-065): only an editor of the faction of the article
 * gets it, whatever the faction of the page is, and no cache keeps a page with it.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class ArticleEditLinkIT {
    private static final String EDIT = "id=\"cen-article-edit\" href=\"/editor/articles/" + CenNewsData.LEAD
            + "?language=en\"><i class=\"bi bi-pencil me-1\" aria-hidden=\"true\"></i>Edit this article</a>";

    @Autowired
    private WebApplicationContext context;
    private MockMvc mvc;

    @BeforeAll
    static void insert(@Autowired final JdbcTemplate jdbc) {
        CenNewsData.remove(jdbc);
        CenNewsData.insert(jdbc);
    }

    @AfterAll
    static void remove(@Autowired final JdbcTemplate jdbc) {
        CenNewsData.remove(jdbc);
    }

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private String article(final RequestPostProcessor reader, final String faction) throws Exception {
        return mvc.perform(get("/news/" + CenNewsData.LEAD).param("faction", faction).with(reader)
                        .header("Accept-Language", "en-GB")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private static RequestPostProcessor role(final String authority) {
        return user("syn-user").authorities(new SimpleGrantedAuthority(authority));
    }

    /** The lead is the article of delphi-council about a decision point, so the page of another faction shows it too. */
    @ParameterizedTest
    @ValueSource(strings = {"delphi-council", "synthetic-faction"})
    void anEditorOfTheFactionOfTheArticleGetsTheButton(final String page) throws Exception {
        assertThat(article(role("ROLE_EDITOR"), page)).containsOnlyOnce(EDIT);
        assertThat(article(role("ROLE_EDITOR_delphi-council"), page)).containsOnlyOnce(EDIT);
    }

    @ParameterizedTest
    @ValueSource(strings = {"delphi-council", "synthetic-faction"})
    void everybodyElseGetsNone(final String page) throws Exception {
        for (RequestPostProcessor reader : new RequestPostProcessor[] {anonymous(), role("ROLE_USER"), role("ROLE_ADMIN"),
            role("ROLE_EDITOR_synthetic-faction"), role("ROLE_EDITOR_unknown-faction")}) {
            assertThat(article(reader, page)).doesNotContain("cen-article-edit", "/editor/articles/");
        }
    }

    @Test
    void theButtonOpensTheShownLanguage() throws Exception {
        String german = mvc.perform(get("/news/" + CenNewsData.LEAD).with(role("ROLE_EDITOR"))
                .header("Accept-Language", "de")).andReturn().getResponse().getContentAsString();

        assertThat(german).contains("/editor/articles/" + CenNewsData.LEAD + "?language=de\"", "Artikel bearbeiten");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/", "/category/mission", "/news/{id}", "/articles/imprint"})
    void noCacheKeepsAPublicPage(final String path) throws Exception {
        for (RequestPostProcessor reader : new RequestPostProcessor[] {anonymous(), role("ROLE_EDITOR")}) {
            mvc.perform(get(path.replace("{id}", CenNewsData.LEAD.toString())).with(reader)).andExpect(status().isOk())
                    .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")));
        }
    }
}
