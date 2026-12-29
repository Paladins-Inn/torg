/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

import de.paladinsinn.torg.cen.CenNewsData;
import de.paladinsinn.torg.cen.TestcontainersConfiguration;
import de.paladinsinn.torg.cen.application.port.in.CategoryView;
import de.paladinsinn.torg.cen.domain.SourceKind;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The category pages (ADR-065) for an anonymous reader with the synthetic news of {@link CenNewsData}: the three views,
 * the pages, the months, the default decision points, and the links that keep the view.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class CategoryPagesIT {
    /** The further operatives, so the category has two pages together with the one of {@link CenNewsData}. */
    private static final int OPERATIVES = CategoryView.PAGE_SIZE + 1;
    private static final Pattern TILE = Pattern.compile("<article class=\"cen-teaser ");

    @Autowired
    private WebApplicationContext context;

    private MockMvc mvc;

    @BeforeAll
    static void insert(@Autowired final JdbcTemplate jdbc) {
        CenNewsData.remove(jdbc);
        CenNewsData.insert(jdbc);
        CenNewsData.fill(jdbc, "OPERATIVE", OPERATIVES);
    }

    @AfterAll
    static void remove(@Autowired final JdbcTemplate jdbc) {
        CenNewsData.remove(jdbc);
    }

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private String page(final String area, final String... parameters) throws Exception {
        var request = get("/category/" + area).header("Accept-Language", "en-GB");
        for (int index = 0; index < parameters.length; index += 2) {
            request.param(parameters[index], parameters[index + 1]);
        }
        return mvc.perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    private static long tiles(final String html) {
        return TILE.matcher(html).results().count();
    }

    @ParameterizedTest
    @EnumSource(SourceKind.class)
    void everyKindHasAPageThatTheNavigationMarksIfItHasALink(final SourceKind kind) throws Exception {
        String html = page(kind.area());

        assertThat(html.split("<h1[ >]", -1)).hasSize(2);
        assertThat(tiles(html)).isPositive();
        String current = "href=\"/category/" + kind.area() + "?faction=delphi-council\" aria-current=\"page\"";
        if (kind == SourceKind.BRIEFING) {
            assertThat(html).contains("<h1 class=\"cen-page-title\">Briefings</h1>").doesNotContain("aria-current=\"page\"");
        } else {
            assertThat(html).containsOnlyOnce(current);
        }
    }

    @Test
    void theTilesAreTheDefaultAndTheListShowsNoTitleImages() throws Exception {
        String tiles = page("mission");
        assertThat(tiles).contains("<title>Missions - Core Earth News</title>", "<ul class=\"cen-tiles\">",
                "cen-teaser-media", "href=\"/category/mission?faction=delphi-council&amp;view=tiles\" aria-current=\"true\"",
                "href=\"/category/mission?faction=delphi-council&amp;view=list\"",
                "href=\"/category/mission?faction=delphi-council&amp;view=calendar\"",
                "href=\"/category/mission?faction=delphi-council&amp;view=tiles&amp;page=1&amp;lang=de\"")
                .containsSubsequence("SYN-NEWS Mission Tile 5", "SYN-NEWS Mission Tile 1", CenNewsData.SECTION_MISSION)
                .doesNotContain("cen-pager");
        assertThat(tiles(tiles)).isEqualTo(CenNewsData.TILES);
        assertThat(page("mission", "view", "unknown")).contains("<ul class=\"cen-tiles\">");

        String list = page("mission", "view", "list");
        assertThat(list).contains("<ul class=\"cen-entries\">", "view=list\" aria-current=\"true\"",
                "SYN-NEWS Mission Tile 5").doesNotContain("cen-teaser-media");
        assertThat(tiles(list)).isEqualTo(CenNewsData.TILES);
    }

    @ParameterizedTest
    @CsvSource({"1, 1", "2, 2", "0, 1", "-7, 1", "99, 2", "99999999999999, 1", "abc, 1", "'', 1"})
    void thePagesHaveTheLatestReleaseFirstAndAWrongPageFallsBack(final String requested, final int shown)
            throws Exception {
        for (String view : new String[] {"tiles", "list"}) {
            String html = page("operative", "view", view, "page", requested);

            assertThat(html).contains("Page " + shown + " of 2",
                    "view=" + view + "&amp;page=" + shown + "&amp;lang=fr\"",
                    "href=\"/category/operative?faction=delphi-council&amp;view=" + view + "&amp;page="
                            + (3 - shown) + "\"");
            assertThat(tiles(html)).isEqualTo(shown == 1 ? CategoryView.PAGE_SIZE : OPERATIVES + 1 - CategoryView.PAGE_SIZE);
        }
    }

    @Test
    void theCalendarShowsTheArticlesOfItsMonth() throws Exception {
        String december = page("mission", "view", "calendar", "month", "2018-12");

        assertThat(december).contains("December 2018", "SYN-NEWS Mission Tile 5", CenNewsData.SECTION_MISSION,
                "href=\"/category/mission?faction=delphi-council&amp;view=calendar&amp;month=2018-11\" rel=\"prev\"",
                "href=\"/category/mission?faction=delphi-council&amp;view=calendar&amp;month=2019-01\" rel=\"next\"",
                "view=calendar&amp;month=2018-12&amp;lang=de\"", "<table class=\"cen-calendar\">",
                "<ul class=\"cen-calendar-days\">", "<th scope=\"col\">Mon</th>",
                "The calendar shows the Core Earth Date (CED)")
                .doesNotContain("No articles in this month.");
        assertThat(page("mission", "view", "calendar", "month", "2019-05"))
                .contains("May 2019", "No articles in this month.").doesNotContain("SYN-NEWS Mission");
    }

    @ParameterizedTest
    @ValueSource(strings = {"garbage", "2026-13", "+999999999-12", "-999999999-01", "0000-01", "0001-01", "9999-12", ""})
    void noMonthBreaksTheCalendar(final String month) throws Exception {
        assertThat(page("mission", "view", "calendar", "month", month)).contains("<table class=\"cen-calendar\">");
    }

    @Test
    void theCurrentMonthMarksToday() throws Exception {
        assertThat(page("mission", "view", "calendar")).contains("cen-calendar-today", "Current month");
    }

    @Test
    void anotherFactionHasTheDefaultDecisionPointsAndAnEmptyCategorySaysSo() throws Exception {
        assertThat(page("decision-point", "faction", "synthetic-faction")).contains("cen-faction-synthetic-faction",
                "href=\"/news/" + CenNewsData.LEAD + "?faction=synthetic-faction\"");
        assertThat(page("briefing", "faction", "other-faction"))
                .contains("No articles of this kind have been released yet.").doesNotContain("cen-tiles");
    }
}
