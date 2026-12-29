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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The public pages of Core Earth News with the synthetic news of {@link CenNewsData} (ADR-065): the structure of the
 * main page, the sanitised Markdown of teasers and texts, the images of an article, the language fallback, the
 * navigation of the categories and languages, the file-based articles of the footer, and the page of a missing page.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class NewsPagesIT {
    private static final String LEAD = "/news/" + CenNewsData.LEAD;

    @Autowired
    private WebApplicationContext context;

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

    private String page(final String path, final String language) throws Exception {
        return mvc.perform(get(path).header("Accept-Language", language)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private static int count(final String html, final String regex) {
        Matcher matcher = Pattern.compile(regex).matcher(html);
        int found = 0;
        while (matcher.find()) {
            found++;
        }
        return found;
    }

    @Test
    void theMainPageHasTheTickerTheRumoursTheLeadTheDecisionPointsAndTheMissionsAndReportsInThisOrder() throws Exception {
        String html = page("/", "en-GB");

        assertThat(count(html, "<h1[ >]")).isEqualTo(1);
        assertThat(html).contains("<html lang=\"en-GB\"", "class=\"cen-body cen-faction-delphi-council\"",
                "href=\"#cen-main\"", "<header class=\"cen-banner\"", "<main id=\"cen-main\"",
                "<footer class=\"cen-footer\"");
        int ticker = html.indexOf("class=\"cen-ticker\"");
        int notes = html.indexOf("id=\"cen-section-note-to-operatives\"");
        int lead = html.indexOf("class=\"cen-lead\"");
        int row = html.indexOf("id=\"cen-section-decision-point\"");
        int activities = html.indexOf("id=\"cen-section-activities\"");
        int briefings = html.indexOf("class=\"cen-briefings\"");
        assertThat(ticker).isPositive().isLessThan(notes);
        assertThat(notes).isLessThan(lead);
        assertThat(lead).isLessThan(row);
        assertThat(row).isLessThan(activities);
        assertThat(activities).isLessThan(briefings);

        assertThat(html.substring(notes, lead)).contains(">Rumours</h2>",
                "<a href=\"/category/note-to-operatives?faction=delphi-council\">More rumours</a>");
        assertThat(count(html.substring(notes, lead), "<article class=\"cen-teaser ")).isEqualTo(4);
        String rowHtml = html.substring(row, activities);
        assertThat(count(rowHtml, "<article class=\"cen-teaser cen-teaser-row\"")).isEqualTo(3);
        assertThat(count(rowHtml, "cen-teaser-image\" style=\"[^\"]*\">\\s*<img src=\"/images/" + CenNewsData.IMAGE
                + "\" alt=\"\"")).isEqualTo(3);
        // the latest one besides the lead article first; cen-data-test has an older one, so a link leads to more
        assertThat(rowHtml).containsSubsequence("SYN-NEWS Decision Point 3", CenNewsData.ROW_TITLE,
                "<a href=\"/category/decision-point?faction=delphi-council\">More decision points</a>")
                .doesNotContain(CenNewsData.LEAD_TITLE);
        assertThat(html.substring(lead, row)).contains(CenNewsData.LEAD_TITLE, "cen-teaser-lead",
                "href=\"/news/" + CenNewsData.LEAD + "?faction=delphi-council\"");
        String mixed = html.substring(activities, briefings);
        assertThat(count(mixed, "<article class=\"cen-teaser ")).isEqualTo(8);
        assertThat(mixed).contains("Missions and reports", "SYN-NEWS Mission Tile 5", "SYN-NEWS Report Tile 1",
                "<a href=\"/category/mission?faction=delphi-council\">More missions</a>",
                "<a href=\"/category/report?faction=delphi-council\">More reports</a>")
                .doesNotContain(CenNewsData.SECTION_MISSION);
        assertThat(html.substring(briefings)).contains(
                "<a href=\"/category/briefing?faction=delphi-council\">Read the briefings</a>");
        assertThat(html).doesNotContain("SYN-NEWS Section Briefing", "SYN-NEWS Section Operative");
    }

    @Test
    @Transactional
    void aMainPageWithoutArticlesSaysSo() throws Exception {
        jdbc.update("UPDATE cen_article SET state = 'WITHDRAWN' WHERE state = 'RELEASED'");

        assertThat(page("/", "en-GB")).contains("No news has been released yet.")
                .doesNotContain("class=\"cen-sections\"", "<article");
    }

    @Test
    void theTickerIsAPlainListWithAPauseButtonAndNoLiveRegion() throws Exception {
        String html = page("/", "en-GB");
        String ticker = html.substring(html.indexOf("<section class=\"cen-ticker\""),
                html.indexOf("</section>", html.indexOf("<section class=\"cen-ticker\"")));

        assertThat(ticker).contains("<ul class=\"cen-ticker-items\">", CenNewsData.TICKER_MISSION,
                CenNewsData.TICKER_NOTE, "aria-pressed=\"false\"", "Pause the ticker", "data-cen-ticker-seconds=\"20\"")
                .doesNotContain("aria-live", "role=\"status\"", "role=\"marquee\"");
        assertThat(html).contains("/js/cen-ticker.js");
        // the one live region of the layout, which announces the messages
        assertThat(count(html, "aria-live")).isEqualTo(1);
    }

    @Test
    void teasersAndTextsAreSanitisedMarkdownWithOnlyTheImagesOfTheArticle() throws Exception {
        String home = page("/", "en-GB");
        assertThat(home).contains("SYN-NEWS lead teaser with <em>emphasis</em>").doesNotContain("<script>alert");

        String detail = page(LEAD, "en-GB");
        assertThat(count(detail, "<h1[ >]")).isEqualTo(1);
        assertThat(detail).contains("<strong>bold</strong>", "<em>emphasis</em>",
                "<img src=\"/images/" + CenNewsData.IMAGE + "\" alt=\"SYN-NEWS map\"",
                "cen-article-image\"", "<img src=\"/images/" + CenNewsData.IMAGE + "\" alt=\"\"",
                "SYN-NEWS foreign",
                "href=\"https://dcis.example.org/missions/")
                .doesNotContain("<script>alert", "/images/" + CenNewsData.FOREIGN_IMAGE)
                .doesNotContain("torg-article-notice");
    }

    @Test
    void anArticleWithoutTheLanguageOfTheReaderShowsTheFallbackWithItsLanguageAndANotice() throws Exception {
        String french = page("/news/" + CenNewsData.article(1), "fr");
        assertThat(french).contains("<html lang=\"fr\"", "torg-article-notice",
                "disponible en français. Il est affiché en anglais à la place.",
                "<div class=\"torg-article-title\" lang=\"en\">", "<div class=\"torg-article-content\" lang=\"en\">");

        String german = page(LEAD, "de");
        assertThat(german).contains(CenNewsData.LEAD_TITLE_DE, "lang=\"de\"").doesNotContain("torg-article-notice");

        String home = page("/", "fr");
        assertThat(home).contains("<span class=\"cen-other-language\">En anglais</span>", "lang=\"en\"");
    }

    @Test
    void theBannerHasTheCategoryNavigationAndTheLanguageBar() throws Exception {
        String html = page("/?faction=synthetic-faction", "en-GB");

        assertThat(html).contains("cen-faction-synthetic-faction",
                "<nav class=\"cen-category-nav\" aria-label=\"Categories\">",
                "href=\"/category/note-to-operatives?faction=synthetic-faction\">Rumours</a>",
                "href=\"/category/decision-point?faction=synthetic-faction\">Decision points</a>",
                "href=\"/category/mission?faction=synthetic-faction\">Missions</a>",
                "href=\"/category/report?faction=synthetic-faction\">Reports</a>",
                "href=\"/category/operative?faction=synthetic-faction\">Heroic operatives</a>",
                "href=\"/?faction=synthetic-faction&amp;lang=de\" lang=\"de\"",
                "hreflang=\"de\"", "alt=\"Deutsch\"", "src=\"/torg/flags/de.svg\"", "aria-current=\"true\"")
                .doesNotContain("href=\"/?faction=delphi-council\"");
        assertThat(page("/?lang=de", "en-GB")).contains("<html lang=\"de\"", "Nachrichten: Delphi Council");
        // only a category page marks a category
        assertThat(page(LEAD, "en-GB")).contains("class=\"cen-category-link\"")
                .doesNotContainPattern("class=\"cen-category-link\"[^>]*aria-current");
    }

    @Test
    void theLogoLinksToTheMainPageAndTheIconsAndTheManifestArePublic() throws Exception {
        String html = page("/?faction=synthetic-faction", "en-GB");

        assertThat(html).contains("<a class=\"cen-brand\" href=\"/?faction=synthetic-faction\">",
                "src=\"/brand/logo-dunkel.svg\" alt=\"Core Earth News\"", "href=\"/favicon.ico\" sizes=\"48x48\"",
                "href=\"/favicon.svg\" type=\"image/svg+xml\"",
                "rel=\"apple-touch-icon\" href=\"/apple-touch-icon.png\"",
                "rel=\"manifest\" href=\"/manifest.webmanifest\"", "<meta name=\"theme-color\" content=\"#0B2B70\">");
        for (String path : new String[] {"/favicon.ico", "/favicon.svg", "/apple-touch-icon.png",
            "/brand/logo-dunkel.svg", "/brand/icon-192.png", "/brand/icon-maskable-512.png"}) {
            mvc.perform(get(path)).andExpect(status().isOk());
        }
        String manifest = mvc.perform(get("/manifest.webmanifest")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(manifest).contains("\"short_name\": \"CEN\"", "\"theme_color\": \"#0B2B70\"",
                "\"purpose\": \"maskable\"");
    }

    @Test
    void theFooterArticlesArePublicAndShowTheirFallbackNotice() throws Exception {
        String home = page("/", "en-GB");
        assertThat(home).contains("/articles/about?faction=delphi-council", "/articles/imprint?faction=delphi-council",
                "/articles/data-protection?faction=delphi-council",
                "/articles/terms-of-service?faction=delphi-council", "/articles/changelog?faction=delphi-council",
                "<a href=\"https://status.example.org/cen\" target=\"_blank\" rel=\"noopener noreferrer\">System Status"
                        + "<span class=\"visually-hidden\"> (opens in a new tab)</span></a>");

        assertThat(page("/articles/imprint?faction=synthetic-faction", "de"))
                .contains("Impressum", "cen-faction-synthetic-faction", "rel=\"alternate\" hreflang=\"de\"")
                .doesNotContain("torg-article-notice");
        assertThat(page("/articles/imprint", "fr")).contains("torg-article-notice", "cen-faction-delphi-council");
        assertThat(page("/articles/changelog?faction=unknown", "en-GB")).contains("Changelog",
                "cen-faction-delphi-council");
        assertThat(page("/articles/about", "en-GB")).contains("<h1");
    }

    @Test
    void aMissingPageShowsThePageNotFoundInTheFrame() throws Exception {
        for (String path : new String[] {"/?faction=unknown-faction", "/category/mission?faction=unknown-faction",
            "/category/mission?view=calendar&faction=unknown-faction", "/category/unknown", "/category/MISSION",
            "/news/" + CenNewsData.article(9).toString()
                .replace("5e", "5f"), "/articles/no-such-article"}) {
            String html = mvc.perform(get(path).header("Accept-Language", "en-GB"))
                    .andExpect(status().isNotFound()).andReturn().getResponse().getContentAsString();
            assertThat(html).as(path).contains("<h1 class=\"cen-page-title\">Page not found</h1>",
                    "This page does not exist or has not been released.", "href=\"#cen-main\"");
        }
    }

    @Test
    void theCoreEarthDateLeadsAndTheReleaseDateHasALabel() throws Exception {
        String ced = "<span class=\"cen-ced\"><abbr title=\"Core Earth Date\">CED</abbr> <time datetime=\"2018-12-14\">"
                + "14 Dec 2018</time></span>";
        for (String path : new String[] {"/", "/news/" + CenNewsData.LEAD}) {
            assertThat(mvc.perform(get(path).header("Accept-Language", "en-GB")).andExpect(status().isOk()).andReturn()
                    .getResponse().getContentAsString())
                    .contains(ced, "<span>Published on <time datetime=\"2026-12-20T");
        }
    }
}
