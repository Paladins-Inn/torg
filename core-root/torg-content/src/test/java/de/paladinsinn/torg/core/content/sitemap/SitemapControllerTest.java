/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.sitemap;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The controller writes the sitemap and the robots rules with absolute addresses of a trusted base (ADR-069). */
class SitemapControllerTest {
    private static final Instant MODIFIED = Instant.parse("2026-12-30T08:09:10.123Z");

    private static SitemapCatalog catalog(final SitemapEntrySource source) {
        return new SitemapCatalog(List.of(source), Duration.ofHours(1), 100,
                Clock.fixed(Instant.parse("2026-12-31T00:00:00Z"), ZoneOffset.UTC));
    }

    private static MockMvc mvc(final SitemapController controller) {
        return MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    void theSitemapListsThePagesWithTimeAndLanguageVersionsBelowTheConfiguredAddress() throws Exception {
        SitemapEntrySource source = () -> List.of(
                SitemapEntry.of("/", MODIFIED),
                new SitemapEntry("/articles/a?lang=de&x=<1>", null,
                        List.of(new SitemapAlternate("de", "/articles/a?lang=de"),
                                new SitemapAlternate("x-default", "/articles/a?lang=en"))));
        SitemapController controller = new SitemapController(catalog(source), RobotsRules.allowAll(),
                " https://codex.example.org/ ");

        String xml = mvc(controller).perform(get("/sitemap.xml").header("Host", "evil.example"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_XML))
                .andReturn().getResponse().getContentAsString();

        assertThat(xml)
                .startsWith("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
                .contains("<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\"",
                        "xmlns:xhtml=\"http://www.w3.org/1999/xhtml\"",
                        "<loc>https://codex.example.org/</loc>", "<lastmod>2026-12-30T08:09:10Z</lastmod>",
                        "<loc>https://codex.example.org/articles/a?lang=de&amp;x=&lt;1&gt;</loc>",
                        "<xhtml:link rel=\"alternate\" hreflang=\"de\" href=\"https://codex.example.org/articles/a?lang=de\"/>",
                        "<xhtml:link rel=\"alternate\" hreflang=\"x-default\" "
                                + "href=\"https://codex.example.org/articles/a?lang=en\"/>")
                .doesNotContain("evil.example")
                .endsWith("</urlset>\n");
    }

    @Test
    void withoutAConfiguredAddressTheAddressOfTheRequestIsUsedButNeverCached() throws Exception {
        SitemapController controller = new SitemapController(
                catalog(() -> List.of(SitemapEntry.of("/x'\""))), RobotsRules.allowAll(), null);
        MockMvc mvc = mvc(controller);

        String forged = mvc.perform(get("/sitemap.xml").header("Host", "evil.example"))
                .andReturn().getResponse().getContentAsString();
        String honest = mvc.perform(get("/sitemap.xml").header("Host", "dcis.example.org"))
                .andReturn().getResponse().getContentAsString();

        assertThat(forged).contains("<loc>http://evil.example/x&apos;&quot;</loc>");
        assertThat(honest).contains("<loc>http://dcis.example.org/x&apos;&quot;</loc>").doesNotContain("evil");
    }

    @Test
    void robotsTxtHasTheRulesTheContextPathAndTheSitemap() throws Exception {
        RobotsRules rules = new RobotsRules(List.of("Crawl slowly."), Duration.ofSeconds(10),
                List.of("/api/", "/login"));
        SitemapController controller = new SitemapController(catalog(List::of), rules, "");

        String robots = mvc(controller).perform(get("/dcis/robots.txt").contextPath("/dcis")
                        .header("Host", "dcis.example.org"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
                .andReturn().getResponse().getContentAsString();

        assertThat(robots).isEqualTo("""
                # Crawl slowly.
                User-agent: *
                Crawl-delay: 10
                Disallow: /dcis/api/
                Disallow: /dcis/login

                Sitemap: http://dcis.example.org/dcis/sitemap.xml
                """);
    }

    @Test
    void robotsTxtWithoutRulesAllowsEverything() throws Exception {
        SitemapController controller = new SitemapController(catalog(List::of), RobotsRules.allowAll(),
                "https://cen.example.org");

        String robots = mvc(controller).perform(get("/robots.txt")).andReturn().getResponse().getContentAsString();

        assertThat(robots).isEqualTo("User-agent: *\n\nSitemap: https://cen.example.org/sitemap.xml\n");
    }

    @ParameterizedTest
    @ValueSource(strings = {"ftp://codex.example.org", "codex.example.org", "https:///x",
        "https://codex.example.org/?a=b", "https://codex.example.org/#top", "/relative"})
    void theConfiguredAddressMustBeAnHttpAddressWithoutQuery(final String address) {
        SitemapCatalog catalog = catalog(List::of);
        RobotsRules rules = RobotsRules.allowAll();

        assertThatThrownBy(() -> new SitemapController(catalog, rules, address))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void anHttpAddressWithAContextPathIsAccepted() throws Exception {
        SitemapController controller = new SitemapController(catalog(() -> List.of(SitemapEntry.of("/"))),
                RobotsRules.allowAll(), "http://localhost:8080/dcis");

        assertThat(mvc(controller).perform(get("/sitemap.xml")).andReturn().getResponse().getContentAsString())
                .contains("<loc>http://localhost:8080/dcis/</loc>");
    }

    @Test
    void theCollaboratorsAreRequired() {
        SitemapCatalog catalog = catalog(List::of);

        assertThatThrownBy(() -> new SitemapController(null, RobotsRules.allowAll(), ""))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new SitemapController(catalog, null, ""))
                .isInstanceOf(NullPointerException.class);
    }
}
