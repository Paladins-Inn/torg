/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.sitemap;

import de.paladinsinn.torg.codex.TestcontainersConfiguration;
import de.paladinsinn.torg.codex.application.port.in.SitemapCatalogQuery;
import de.paladinsinn.torg.codex.characterization.DrmSeedArea;
import de.paladinsinn.torg.codex.characterization.DrmSeedArea.Variant;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.catalog.CatalogSlugs;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The sitemap of the Torg Codex (ADR-069) names only the reader pages of an anonymous reader: the free-tier entries,
 * never a teaser, an entry of another product, or an unassigned entry (ADR-019), and it is the same for a signed-in
 * owner. It uses the deterministic entries of {@code sql/catalog-drm-seed.sql}.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Sql(scripts = "/sql/catalog-drm-seed.sql", executionPhase = BEFORE_TEST_CLASS)
@Sql(scripts = "/sql/catalog-drm-cleanup.sql", executionPhase = AFTER_TEST_CLASS)
class CodexSitemapTest {
    private static final RequestPostProcessor AYSLE_OWNER = user("sitemap-aysle-owner")
            .authorities(List.of(new SimpleGrantedAuthority("ROLE_sourcebook-aysle"),
                    new SimpleGrantedAuthority("ROLE_drm-third-product")));

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private SitemapCatalogQuery query;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private static String readerPath(final DrmSeedArea area, final Variant variant) {
        CatalogArea catalogArea = CatalogArea.fromPathSegment(area.collection()).orElseThrow();
        // The seed gives the free-tier cosm the slug of the cosm filter, DrmSeedArea.COSM.
        String slug = area == DrmSeedArea.COSMS && variant == Variant.CORE
                ? DrmSeedArea.COSM : CatalogSlugs.normalize(area.name(variant));
        return catalogArea.detailPath(slug);
    }

    @ParameterizedTest
    @EnumSource(DrmSeedArea.class)
    void onlyTheFreeTierEntryOfEachAreaIsListed(final DrmSeedArea area) throws Exception {
        List<String> paths = query.publicPaths();

        assertThat(paths).contains(readerPath(area, Variant.CORE))
                .doesNotContain(readerPath(area, Variant.AYSLE), readerPath(area, Variant.THIRD),
                        readerPath(area, Variant.UNASSIGNED));
        mvc.perform(get(readerPath(area, Variant.CORE))).andExpect(status().isOk());
    }

    @Test
    void theHomeAndEveryCategoryAreListed() {
        assertThat(query.publicPaths()).startsWith("/")
                .containsAll(java.util.Arrays.stream(CatalogArea.values()).map(CatalogArea::canonicalPath).toList());
    }

    @Test
    void anOwnerOfEveryProductGetsTheSamePages() {
        List<String> anonymous = query.publicPaths();
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                "sitemap-aysle-owner", "n/a", List.of(new SimpleGrantedAuthority("ROLE_sourcebook-aysle"),
                        new SimpleGrantedAuthority("ROLE_drm-third-product"))));

        assertThat(query.publicPaths()).isEqualTo(anonymous);
    }

    @Test
    void theSitemapIsPublicAndTheSameSignedInAndAnonymous() throws Exception {
        String anonymous = mvc.perform(get("/sitemap.xml"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_XML))
                .andReturn().getResponse().getContentAsString();
        String signedIn = mvc.perform(get("/sitemap.xml").with(AYSLE_OWNER))
                .andReturn().getResponse().getContentAsString();

        assertThat(signedIn).isEqualTo(anonymous);
        assertThat(anonymous).contains("<loc>http://localhost/</loc>", "<loc>http://localhost/spells</loc>")
                .doesNotContain("drm-spell-aysle", "drm-spell-third", "drm-spell-unassigned", "/api/", "/admin");
    }

    @Test
    void robotsTxtNamesTheSitemap() throws Exception {
        assertThat(mvc.perform(get("/robots.txt")).andReturn().getResponse().getContentAsString())
                .contains("Sitemap: http://localhost/sitemap.xml", "Disallow: /user-profile");
    }
}
