/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex;

import de.paladinsinn.torg.codex.api.observability.ArticleViewObservabilityAdapter;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.json.JsonParserFactory;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * File-based articles (ADR-045): the reader page {@code /articles/<slug>} and the unchanged read API
 * {@code /api/articles} serve the Markdown files, censor them through the current user's products and never show
 * the front matter. There is no article index, and the footer links the credits and the changelog directly.
 */
@Import(de.paladinsinn.torg.codex.TestcontainersConfiguration.class)
@SpringBootTest
class CodexArticleControllerTest {
    private static final String CHANGELOG = "b3a08d46-d21c-48f4-a733-db747f9051f3";
    /** The synthetic credits of codex-data-test (ADR-047). */
    private static final String CREDITS = "5e000000-00a7-4000-8000-0000000000c1";
    private static final String DRM_ARTICLE = "d7a00000-000f-4000-8000-000000000001";
    private static final RequestPostProcessor AYSLE_OWNER = user("article-aysle-owner")
            .authorities(List.of(new SimpleGrantedAuthority("ROLE_sourcebook-aysle")));

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private MeterRegistry meterRegistry;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).apply(springSecurity()).build();
    }

    @Test
    void eachOpenedArticleCountsAsAViewOfItsSlugButAnUnknownSlugDoesNot() throws Exception {
        double before = articleViews("credits");

        mockMvc.perform(get("/articles/credits")).andExpect(status().isOk());
        mockMvc.perform(get("/articles/no-such-article")).andExpect(status().isNotFound());

        assertThat(articleViews("credits")).isEqualTo(before + 1);
        assertThat(meterRegistry.find(ArticleViewObservabilityAdapter.VIEW_COUNTER).tag("slug", "no-such-article")
                .counter()).isNull();
    }

    @Test
    void anArticleWithoutVariantInTheSessionLanguageIsShownInEnglish() throws Exception {
        String english = mockMvc.perform(get("/articles/credits")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String german = mockMvc.perform(get("/articles/credits").locale(java.util.Locale.GERMAN))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        // The German page shows the English text, and a note above it says so.
        assertThat(german).contains("<article", "This article is not available in German.");
        assertThat(german.substring(german.indexOf("<div class=\"codex-prose\">"), german.indexOf("</article>")))
                .isEqualTo(english.substring(english.indexOf("<div class=\"codex-prose\">"), english.indexOf("</article>")));
    }

    private double articleViews(final String slug) {
        Counter counter = meterRegistry.find(ArticleViewObservabilityAdapter.VIEW_COUNTER).tag("slug", slug).counter();
        return counter == null ? 0 : counter.count();
    }

    @Test
    void theChangelogPageShowsTitleAndBodyButNoFrontMatter() throws Exception {
        String html = mockMvc.perform(get("/articles/changelog"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "private, no-store"))
                .andReturn().getResponse().getContentAsString();

        assertThat(html).contains("<title>Changelog - Torg Codex</title>", "<h1 class=\"h2 mb-0\">Changelog</h1>",
                        "1.3.1 (2026-12-15)")
                .doesNotContain("title: \"Changelog\"", "id: " + CHANGELOG, "<hr");
    }

    @Test
    void anArticleWithoutVariantInTheRequestedLanguageIsShownInEnglishWithANote() throws Exception {
        String html = mockMvc.perform(get("/articles/changelog").locale(java.util.Locale.GERMAN))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(html).contains("This article is not available in German. It is shown in English instead.",
                "<h1 class=\"h2 mb-0\">Changelog</h1>");
    }

    @Test
    void theArticleSitsOnTheParchmentCardSoItsInkStaysReadableOverTheMarble() throws Exception {
        String html = mockMvc.perform(get("/articles/changelog")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String article = html.substring(html.indexOf("<article"), html.indexOf("</article>"));

        // ADR-029: only .card (and friends) carry paper.png and the dark-ink palette; bare content
        // inherits the light-on-marble body colors, so the rendered prose would be dark on dark blue.
        assertThat(article).startsWith("<article class=\"codex-article card ")
                .contains("<div class=\"card-body", "<h1 class=\"h2 mb-0\">Changelog</h1>",
                        "<div class=\"codex-prose\">", "1.3.1 (2026-12-15)");
    }

    @Test
    void articleTextIsCensoredByTheCallersProducts() throws Exception {
        String anonymous = mockMvc.perform(get("/articles/drm-article")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String owner = mockMvc.perform(get("/articles/drm-article").with(AYSLE_OWNER)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(anonymous).contains("DRM-CORE-PASSAGE", "DRM-AYSLE-TEASER")
                .doesNotContain("DRM-UPSELL-PASSAGE", "DRM-AYSLE-OWNER-ONLY");
        assertThat(owner).contains("DRM-CORE-PASSAGE", "DRM-AYSLE-OWNER-ONLY").doesNotContain("DRM-AYSLE-TEASER");
    }

    @Test
    void localImagesOfAnArticleSurviveTheSanitizerAndAreServed() throws Exception {
        String html = mockMvc.perform(get("/articles/credits")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(html).contains("src=\"/static/icons/move_fly.svg\"");
        mockMvc.perform(get("/static/icons/move_fly.svg")).andExpect(status().isOk());
    }

    @Test
    void unknownArticlesAndTheIndexAreNotFound() throws Exception {
        String missing = mockMvc.perform(get("/articles/no-such-article")).andExpect(status().isNotFound())
                .andReturn().getResponse().getContentAsString();

        assertThat(missing).contains("Article not found");
        mockMvc.perform(get("/articles").accept("text/html")).andExpect(status().isNotFound());
    }

    @Test
    void theArticleAboutHasAnEnglishAndAGermanText() throws Exception {
        assertThat(mockMvc.perform(get("/articles/about")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()).contains("About the Torg Codex</h1>");
        assertThat(mockMvc.perform(get("/articles/about").param("lang", "de")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()).contains("Über den Torg Codex</h1>");
    }

    @Test
    void theFooterLinksTheLegalPagesAndTheChangelogButNoCatalogPages() throws Exception {
        String html = mockMvc.perform(get("/articles/changelog")).andReturn().getResponse().getContentAsString();
        String footer = html.substring(html.indexOf("<footer"), html.indexOf("</footer>"));

        assertThat(footer).contains("href=\"/articles/imprint\"", "href=\"/articles/data-protection\"",
                        "href=\"/articles/terms-of-service\"", "href=\"/articles/changelog\"")
                .doesNotContain("href=\"/articles/credits\"",
                        "href=\"/publications\"", "href=\"/articles\"", "href=\"/tags\"");
    }

    @Test
    void theReferenceSectionOfTheSidebarLinksTheCreditsButNotTheChangelog() throws Exception {
        String html = mockMvc.perform(get("/articles/changelog")).andReturn().getResponse().getContentAsString();
        String reference = html.substring(html.indexOf("id=\"nav-section-reference\""));
        reference = reference.substring(0, reference.indexOf("</ul>"));

        assertThat(reference).contains("href=\"/articles/credits\"").doesNotContain("href=\"/articles/changelog\"");
    }

    @Test
    void theImprintNamesTheLegallyRequiredDetails() throws Exception {
        String html = mockMvc.perform(get("/articles/imprint")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(html).contains("§ 5 DDG", "§ 18 Abs. 2 MStV", "mailto:");
    }

    @Test
    void theLanguageParameterSwitchesTheImprintToGermanAndRemembersTheChoice() throws Exception {
        String english = mockMvc.perform(get("/articles/imprint")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        var german = mockMvc.perform(get("/articles/imprint").param("lang", "de"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_LANGUAGE, "de"))
                .andReturn().getResponse();

        assertThat(english).contains("<h1 class=\"h2 mb-0\">Imprint</h1>", "Information conforming § 5 DDG")
                .doesNotContain("Angaben gemäß § 5 DDG");
        assertThat(german.getContentAsString()).contains("<h1 class=\"h2 mb-0\">Impressum</h1>",
                "Angaben gemäß § 5 DDG").doesNotContain("This article is not available in");
        assertThat(german.getHeaders(HttpHeaders.SET_COOKIE)).anyMatch(cookie -> cookie.startsWith("TORG_LANG=de;"));
        assertThat(german.getHeaders(HttpHeaders.VARY)).contains(HttpHeaders.ACCEPT_LANGUAGE, HttpHeaders.COOKIE);
    }

    @Test
    void theRememberedLanguageCookieShowsTheGermanImprintWithoutParameter() throws Exception {
        String html = mockMvc.perform(get("/articles/imprint").cookie(new Cookie("TORG_LANG", "de")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(html).contains("Angaben gemäß § 5 DDG");
    }

    @Test
    void theAliasParameterHlSwitchesTheLanguageLikeLang() throws Exception {
        var response = mockMvc.perform(get("/articles/imprint").param("hl", "de")).andExpect(status().isOk())
                .andReturn().getResponse();

        assertThat(response.getContentAsString()).contains("Angaben gemäß § 5 DDG");
        assertThat(response.getHeaders(HttpHeaders.SET_COOKIE)).anyMatch(cookie -> cookie.startsWith("TORG_LANG=de;"));
    }

    @Test
    void theNoteNamesTheLanguageChosenByTheParameterNotTheBrowserLanguage() throws Exception {
        String html = mockMvc.perform(get("/articles/changelog").param("lang", "es").locale(java.util.Locale.GERMAN))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(html).contains("This article is not available in Spanish. It is shown in English instead.")
                .doesNotContain("not available in German");
    }

    @Test
    void theApiAndTheDiscordPathsIgnoreTheLanguageSwitch() throws Exception {
        for (String path : List.of("/api/articles", "/discord/interactions")) {
            var response = mockMvc.perform(get(path).param("lang", "de")).andReturn().getResponse();

            assertThat(response.getHeaders(HttpHeaders.SET_COOKIE)).as(path).noneMatch(c -> c.startsWith("TORG_LANG="));
            // The switch is ignored: a rendered page keeps the default language, and no response varies by cookie.
            assertThat(response.getHeader(HttpHeaders.CONTENT_LANGUAGE)).as(path).isNotEqualTo("de");
            assertThat(response.getHeaders(HttpHeaders.VARY)).as(path).doesNotContain(HttpHeaders.COOKIE);
        }
    }

    @Test
    void theReadApiServesTheFilesWithTheirFormerIds() throws Exception {
        List<Object> list = JsonParserFactory.getJsonParser().parseList(mockMvc.perform(get("/api/articles"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());

        assertThat(list).extracting(entry -> (Object) ((Map<?, ?>) entry).get("id"))
                .contains(CHANGELOG, CREDITS, DRM_ARTICLE);
        Map<String, Object> changelog = JsonParserFactory.getJsonParser().parseMap(mockMvc
                .perform(get("/api/articles/" + CHANGELOG)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        assertThat(changelog).containsEntry("name", "Changelog").containsEntry("publications", List.of());
        assertThat(String.valueOf(changelog.get("text"))).contains("<h2>1.3.1 (2026-12-15)</h2>")
                .doesNotContain("title:");
        mockMvc.perform(get("/api/articles/" + UUID.randomUUID())).andExpect(status().isNotFound());
    }
}
