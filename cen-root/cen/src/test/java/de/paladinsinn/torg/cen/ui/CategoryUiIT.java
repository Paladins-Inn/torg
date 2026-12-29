/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.ui;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.LoadState;
import de.paladinsinn.torg.core.test.ui.LayoutRules;
import de.paladinsinn.torg.core.test.ui.UiDevice;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.regex.Pattern;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/**
 * The views of a category page of Core Earth News in the browser on every device (ADR-058, ADR-065): the switch between the
 * views, the grid of the calendar on wide screens and the list of the days on a phone, the navigation of the months, and no
 * sideways scrolling, also at 320 CSS px. With the Maven profile {@code ui-screenshots}, the test writes the screenshots of
 * the user documentation.
 */
class CategoryUiIT extends CenUiTestSupport {
    private static final String MISSIONS = "/category/mission?faction=delphi-council";
    private static final int REFLOW_WIDTH = 320;

    private void capture(final Page page, final String view, final UiDevice device) {
        page.waitForLoadState(LoadState.NETWORKIDLE);
        screenshots().capture(page, "cen", "news", "category-" + view, "reader", device);
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void theReaderSwitchesBetweenTheViews(final UiDevice device) {
        Page page = open(device, MISSIONS);
        Locator current = page.locator(".cen-view-link[aria-current='true']");

        assertThat(current).hasText(Pattern.compile("Tiles"));
        LayoutRules.assertColumns(page.locator(".cen-tiles > li"), switch (device) {
            case PHONE -> 1;
            case TABLET -> 2;
            case DESKTOP -> 4;
        });
        LayoutRules.assertNoHorizontalOverflow(page);
        capture(page, "tiles", device);

        page.locator(".cen-view-link").getByText("List").click();
        page.waitForURL(Pattern.compile("view=list$"));
        assertThat(current).hasText(Pattern.compile("List"));
        LayoutRules.assertColumns(page.locator(".cen-entries > li"), 1);
        LayoutRules.assertNoHorizontalOverflow(page);
        capture(page, "list", device);

        page.locator(".cen-view-link").getByText("Calendar").click();
        page.waitForURL(Pattern.compile("view=calendar$"));
        assertThat(current).hasText(Pattern.compile("Calendar"));
        LayoutRules.assertNoHorizontalOverflow(page);
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void theCalendarIsAGridOrAListOfTheDaysAndLeadsToTheNextMonth(final UiDevice device) {
        Page page = open(device, MISSIONS + "&view=calendar&month=2018-12");
        boolean phone = device == UiDevice.PHONE;

        assertThat(page.locator("h2")).hasText("December 2018");
        Locator grid = page.locator(".cen-calendar");
        Locator days = page.locator(".cen-calendar-days");
        assertThat(phone ? days : grid).isVisible();
        assertThat(phone ? grid : days).isHidden();
        assertThat((phone ? days : grid).locator("a")).hasCount(6);
        LayoutRules.assertNoHorizontalOverflow(page);
        capture(page, "calendar", device);

        page.locator("a[rel=next]").click();
        page.waitForURL(Pattern.compile("month=2019-01$"));
        assertThat(page.locator("h2")).hasText("January 2019");
        assertThat(page.locator(".cen-empty")).hasText("No articles in this month.");
        page.locator(".cen-language-link[lang=de]").click();
        page.waitForURL(Pattern.compile("view=calendar&month=2019-01&lang=de$"));
        assertThat(page.locator("h2")).hasText("Januar 2019");
    }

    @ParameterizedTest
    @CsvSource({"tiles", "list", "calendar&month=2018-12"})
    void noViewScrollsSideways(final String view) {
        Page page = open(UiDevice.DESKTOP, MISSIONS + "&view=" + view);
        for (int width : new int[] {REFLOW_WIDTH, 576, 768, 992}) {
            page.setViewportSize(width, 640);
            LayoutRules.assertNoHorizontalOverflow(page);
        }
    }
}
