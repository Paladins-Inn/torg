/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.ui;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.LoadState;
import com.microsoft.playwright.options.ReducedMotion;
import de.paladinsinn.torg.cen.CenNewsData;
import de.paladinsinn.torg.core.test.ui.LayoutRules;
import de.paladinsinn.torg.core.test.ui.UiDevice;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.microsoft.playwright.options.AriaRole;
import org.assertj.core.data.Offset;

import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The public pages of Core Earth News in the browser on every device (ADR-058, ADR-065): the layout of the main page
 * (the areas one below the other, the lead article across the full width, the decision points stacked on a phone, no
 * sideways scrolling, also at 320 CSS px), the news ticker with its pause button and without movement for reduced
 * motion (WCAG 2.2.2), the category navigation, the language switch, and the detail page. With the Maven profile
 * {@code ui-screenshots}, the layout test writes the screenshots of the user documentation.
 */
class NewsPortalUiIT extends CenUiTestSupport {
    private static final String HOME = "/?faction=" + CenNewsData.FACTION;
    private static final String ROW_TEASERS = ".cen-row .cen-teaser";
    private static final String SECTIONS = ".cen-sections .cen-section";
    private static final String TICKER = "[data-cen-ticker]";
    private static final String TOGGLE = "[data-cen-ticker-toggle]";
    private static final String ITEMS = ".cen-ticker-items";
    private static final int REFLOW_WIDTH = 320;

    private static String animation(final Page page, final String property) {
        return (String) page.locator(ITEMS).evaluate("e => getComputedStyle(e)." + property);
    }

    private static double width(final Locator element) {
        return ((Number) element.evaluate("e => e.getBoundingClientRect().width")).doubleValue();
    }

    /** A URL pattern that ends with the path and query; a glob would read the {@code ?} as a wildcard. */
    private static Pattern ending(final String pathAndQuery) {
        return Pattern.compile(Pattern.quote(pathAndQuery) + "$");
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void theMainPageLooksLikeANewsPortalOnEveryDevice(final UiDevice device) {
        Page page = open(device, HOME);

        LayoutRules.assertNoHorizontalOverflow(page);
        Locator row = page.locator(ROW_TEASERS);
        assertThat(row).hasCount(3);
        LayoutRules.assertColumns(row, device == UiDevice.PHONE ? 1 : 3);
        // the lead article spans the width of the row
        Locator lead = page.locator(".cen-lead");
        LayoutRules.assertVisible(lead);
        assertThat(width(lead)).isCloseTo(width(page.locator(".cen-row")), Offset.offset(1.0));
        Locator sections = page.locator(SECTIONS);
        assertThat(sections).hasCount(CenNewsData.SECTIONS);
        // the areas stand one below the other; NewsTilesUiIT checks the tiles inside
        LayoutRules.assertColumns(sections, 1);
        // the order from top to bottom: ticker, rumours, lead, decision points, missions and reports, briefings
        List<Double> tops = Stream.of(TICKER, "#cen-section-note-to-operatives", ".cen-lead",
                        "#cen-section-decision-point", "#cen-section-activities", ".cen-briefings")
                .map(selector -> ((Number) page.locator(selector)
                        .evaluate("e => e.getBoundingClientRect().top")).doubleValue())
                .toList();
        assertThat(tops).isSorted();
        assertThat(page.locator("h1")).hasCount(1);

        page.waitForLoadState(LoadState.NETWORKIDLE);
        screenshots().capture(page, "cen", "news", "home", "reader", device);

        page.setViewportSize(REFLOW_WIDTH, 640);
        LayoutRules.assertNoHorizontalOverflow(page);
        LayoutRules.assertColumns(page.locator(ROW_TEASERS), 1);
        LayoutRules.assertInsideViewport(page.locator(TOGGLE));
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void theTickerMovesUntilTheReaderPausesItWithTheKeyboard(final UiDevice device) {
        Page page = open(device, HOME);
        Locator toggle = page.locator(TOGGLE);

        LayoutRules.assertVisible(toggle);
        assertThat(page.locator(TICKER)).hasClass(Pattern.compile("cen-ticker-animated"));
        assertThat(animation(page, "animationName")).isEqualTo("cen-ticker-move");
        assertThat(page.locator(TICKER)).not().hasAttribute("aria-live", Pattern.compile(".*"));
        assertThat(page.locator(ITEMS + " li")).hasCount(2);

        toggle.focus();
        // the focus in the ticker stops the movement
        assertThat(animation(page, "animationPlayState")).isEqualTo("paused");
        page.keyboard().press("Enter");
        assertThat(toggle).hasAttribute("aria-pressed", "true");
        assertThat(toggle).hasAccessibleName("Pause the ticker");
        page.locator("h1").evaluate("e => e.closest('main').focus()");
        assertThat(animation(page, "animationPlayState")).isEqualTo("paused");

        toggle.focus();
        page.keyboard().press("Space");
        assertThat(toggle).hasAttribute("aria-pressed", "false");
        page.locator("#cen-main").focus();
        page.mouse().move(0, 0);
        assertThat(animation(page, "animationPlayState")).isEqualTo("running");
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void theTickerIsAStaticListForReducedMotion(final UiDevice device) {
        Page page = open(device, HOME);
        page.emulateMedia(new Page.EmulateMediaOptions().setReducedMotion(ReducedMotion.REDUCE));

        assertThat(page.locator(TOGGLE)).isHidden();
        assertThat(animation(page, "animationName")).isEqualTo("none");
        assertThat(page.locator(ITEMS)).containsText(CenNewsData.TICKER_MISSION);
        LayoutRules.assertVisible(page.locator(ITEMS + " li").first());
        LayoutRules.assertNoHorizontalOverflow(page);
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void theReaderOpensACategoryAndSwitchesTheLanguageInTheBannerWithTheFaction(final UiDevice device) {
        Page page = open(device, "/?faction=synthetic-faction");
        assertThat(page.locator("body")).hasClass(Pattern.compile("cen-faction-synthetic-faction"));
        assertThat(page.locator(".cen-category-link")).hasCount(5);
        assertThat(page.locator(".cen-category-link[aria-current]")).hasCount(0);

        page.locator(".cen-category-link").getByText("Decision points").click();
        page.waitForURL(ending("/category/decision-point?faction=synthetic-faction"));
        assertThat(page.locator("body")).hasClass(Pattern.compile("cen-faction-synthetic-faction"));
        assertThat(page.locator(".cen-category-link[aria-current='page']")).hasText("Decision points");
        LayoutRules.assertNoHorizontalOverflow(page);
        page.locator(".cen-brand").click();
        page.waitForURL(ending("/?faction=synthetic-faction"));

        page.getByRole(AriaRole.LINK,
                new Page.GetByRoleOptions().setName("Deutsch")).click();
        page.waitForURL(ending("/?faction=synthetic-faction&lang=de"));
        assertThat(page.locator("html")).hasAttribute("lang", "de");
        assertThat(page.locator(".cen-language-link[aria-current='true']")).hasAttribute("hreflang", "de");
        assertThat(page.locator(".cen-ticker-label")).hasText("Eilmeldungen");
        LayoutRules.assertNoHorizontalOverflow(page);
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void theDetailPageShowsTheFullArticle(final UiDevice device) {
        Page page = open(device, HOME);

        page.locator(".cen-lead .cen-teaser-title a").click();
        page.waitForURL(ending("/news/" + CenNewsData.LEAD + "?faction=" + CenNewsData.FACTION));
        assertThat(page.locator("h1")).hasText(CenNewsData.LEAD_TITLE);
        assertThat(page.locator(".torg-article-content")).hasAttribute("lang", "en");
        assertThat(page.locator(".cen-article-image img")).hasAttribute("alt", "");
        assertThat(page.locator(".cen-article-text img")).hasAttribute("alt", "SYN-NEWS map");
        assertThat(page.locator(".cen-article-text a")).hasText("SYN-NEWS mission in the DCIS");
        LayoutRules.assertNoHorizontalOverflow(page);
        page.waitForLoadState(LoadState.NETWORKIDLE);
        screenshots().capture(page, "cen", "news", "article", "reader", device);

        page.navigate(url("/news/" + CenNewsData.article(1) + "?faction=" + CenNewsData.FACTION + "&lang=fr"));
        assertThat(page.locator("html")).hasAttribute("lang", "fr");
        assertThat(page.locator(".torg-article-notice")).isVisible();
        assertThat(page.locator(".torg-article-title")).hasAttribute("lang", "en");
        LayoutRules.assertNoHorizontalOverflow(page);
    }
}
