/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

import de.paladinsinn.torg.cen.CenNewsData;
import de.paladinsinn.torg.cen.TestcontainersConfiguration;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.core.content.sitemap.SitemapCatalog;
import de.paladinsinn.torg.core.content.sitemap.SitemapEntry;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The sitemap of Core Earth News (ADR-069) lists the main page, the category pages, and every released article once,
 * never an article that is not released, and never an editor, admin, or profile page. It is public, the same for an
 * editor, and the robots rules name it.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class CenSitemapIT {
    @Autowired
    private WebApplicationContext context;

    @Autowired
    private SitemapCatalog catalog;

    @Autowired
    private JdbcTemplate jdbc;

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

    @Test
    void theSitemapListsEachReleasedArticleOnceAndNothingElseOfTheArticles() {
        List<String> paths = catalog.entries().stream().map(SitemapEntry::path).toList();
        List<UUID> released = jdbc.queryForList(
                "SELECT id FROM cen_article WHERE state = 'RELEASED' AND faction_slug IN ('delphi-council')", UUID.class);
        List<UUID> hidden = jdbc.queryForList("SELECT id FROM cen_article WHERE state <> 'RELEASED'", UUID.class);

        assertThat(paths).startsWith("/").doesNotHaveDuplicates()
                .contains("/news/" + CenNewsData.LEAD)
                .containsAll(java.util.Arrays.stream(SourceKind.values()).map(kind -> "/category/" + kind.area())
                        .toList())
                .containsAll(released.stream().map(id -> "/news/" + id).toList())
                .contains("/articles/changelog", "/articles/data-protection?lang=de")
                .noneMatch(path -> path.startsWith("/editor") || path.startsWith("/admin")
                        || path.startsWith("/user-profile") || path.contains("faction="));
        assertThat(hidden).isNotEmpty();
        assertThat(paths).doesNotContainAnyElementsOf(hidden.stream().map(id -> "/news/" + id).toList());
    }

    @Test
    void theSitemapIsPublicAndTheSameForAnEditor() throws Exception {
        String anonymous = mvc.perform(get("/sitemap.xml")).andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_XML))
                .andReturn().getResponse().getContentAsString();
        String editor = mvc.perform(get("/sitemap.xml").with(user("editor").roles("EDITOR")))
                .andReturn().getResponse().getContentAsString();

        assertThat(editor).isEqualTo(anonymous);
        assertThat(anonymous).contains("<loc>http://localhost/</loc>");
    }

    @Test
    void robotsTxtIsPublicAndNamesTheSitemap() throws Exception {
        assertThat(mvc.perform(get("/robots.txt")).andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
                .andReturn().getResponse().getContentAsString())
                .contains("Disallow: /editor/", "Disallow: /admin/", "Sitemap: http://localhost/sitemap.xml");
    }
}
