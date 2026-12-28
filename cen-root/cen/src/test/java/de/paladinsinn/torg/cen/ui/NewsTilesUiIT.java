/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.ui;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.ReducedMotion;
import de.paladinsinn.torg.cen.CenNewsData;
import de.paladinsinn.torg.core.test.ui.LayoutRules;
import de.paladinsinn.torg.core.test.ui.UiDevice;
import org.assertj.core.data.Offset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.regex.Pattern;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The tiles of the main page of Core Earth News in the browser (ADR-058, ADR-065): each decision point has a third
 * of the width, the lead article the full width, and the other areas have four columns on a desktop, two on
 * a tablet, and one on a phone. The page never scrolls sideways, and a tile is one link for the mouse and the keyboard.
 */
class NewsTilesUiIT extends CenUiTestSupport {
    private static final String HOME = "/?faction=" + CenNewsData.FACTION;
    private static final String ROW = ".cen-row";
    private static final String LEAD = ".cen-teaser-lead";
    private static final Offset<Double> PIXEL = Offset.offset(1.5);
    private static final int REFLOW_WIDTH = 320;

    private static double box(final Locator element, final String property) {
        return ((Number) element.evaluate("(e, name) => e.getBoundingClientRect()[name]", property)).doubleValue();
    }

    /** The width of one of several equal columns with the gap of the grid between them. */
    private static double column(final Locator grid, final int columns) {
        double gap = ((Number) grid.evaluate("e => parseFloat(getComputedStyle(e).columnGap)")).doubleValue();
        return (box(grid, "width") - gap * (columns - 1)) / columns;
    }

    private static Locator tiles(final Page page, final String area) {
        return page.locator("#cen-section-" + area + " + .cen-tiles > li");
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void everyAreaOfTilesHasTheSameGridAcrossTheFullWidth(final UiDevice device) {
        Page page = open(device, HOME);
        int columns = switch (device) {
            case PHONE -> 1;
            case TABLET -> 2;
            case DESKTOP -> 4;
        };

        for (String area : List.of("activities", "note-to-operatives")) {
            Locator grid = page.locator("#cen-section-" + area + " + .cen-tiles");
            assertThat(box(grid, "width")).as(area).isCloseTo(box(page.locator(LEAD), "width"), PIXEL);
            assertThat(box(tiles(page, area).first(), "width")).as(area).isCloseTo(column(grid, columns), PIXEL);
            LayoutRules.assertColumns(tiles(page, area), columns);
        }
        assertThat(tiles(page, "activities")).hasCount(8);
        assertThat(tiles(page, "note-to-operatives")).hasCount(4);
        // the tiles of a row are equally high, with and without a title image
        Locator activities = page.locator("#cen-section-activities + .cen-tiles .cen-teaser");
        for (int index = 1; index < columns; index++) {
            assertThat(box(activities.nth(index), "height")).isCloseTo(box(activities.first(), "height"), PIXEL);
        }
        assertThat(page.locator("#cen-section-activities + .cen-tiles .cen-teaser-image img")).not().hasCount(0);
    }

    @ParameterizedTest
    @EnumSource(value = UiDevice.class, names = {"TABLET", "DESKTOP"})
    void aDecisionPointKeepsItsThirdOfTheWidth(final UiDevice device) {
        Page page = open(device, HOME);
        Locator points = page.locator(ROW + " > li");
        double third = column(page.locator(ROW), 3);

        assertThat(box(page.locator(ROW), "width")).isCloseTo(box(page.locator(LEAD), "width"), PIXEL);
        for (int number = 3; number > 0; number--) {
            assertThat(points).hasCount(number);
            assertThat(box(points.first(), "width")).as("%s tiles", number).isCloseTo(third, PIXEL);
            points.last().evaluate("e => e.remove()");
        }
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void theLeadArticleHasTheFullWidthWithAndWithoutItsImage(final UiDevice device) {
        Page page = open(device, HOME);
        Locator lead = page.locator(LEAD);
        Locator image = lead.locator(".cen-teaser-media");
        Locator body = lead.locator(".cen-teaser-body");

        double content = ((Number) page.locator("#cen-main").evaluate("e => { const s = getComputedStyle(e);"
                + " return e.clientWidth - parseFloat(s.paddingLeft) - parseFloat(s.paddingRight); }")).doubleValue();
        assertThat(box(lead, "width")).isCloseTo(content, PIXEL);
        if (device == UiDevice.PHONE) {
            assertThat(box(body, "top")).isGreaterThanOrEqualTo(box(image, "bottom") - 1);
        } else {
            assertThat(box(body, "left")).isGreaterThanOrEqualTo(box(image, "right") - 1);
            assertThat(box(body, "top")).isCloseTo(box(image, "top"), PIXEL);
        }

        image.evaluate("e => e.remove()");
        assertThat(box(body, "width")).isCloseTo(box(lead, "width") - 2, PIXEL);
    }

    @ParameterizedTest
    @ValueSource(ints = {REFLOW_WIDTH, 400, 576, 768, 992, 1280})
    void noWidthScrollsSideways(final int width) {
        Page page = open(UiDevice.DESKTOP, HOME);
        page.setViewportSize(width, 640);

        LayoutRules.assertNoHorizontalOverflow(page);
        if (width == REFLOW_WIDTH) {
            LayoutRules.assertColumns(tiles(page, "activities"), 1);
            LayoutRules.assertInsideViewport(page.locator(LEAD));
        }
    }

    @Test
    void theKeyboardReachesEveryTileOnceAndOpensIt() {
        Page page = open(UiDevice.DESKTOP, HOME);
        Locator links = page.locator(".cen-teaser a");
        int tiles = page.locator(".cen-teaser").count();
        assertThat(links).hasCount(tiles);

        links.first().focus();
        for (int index = 0; index < tiles; index++) {
            assertThat(links.nth(index)).isFocused();
            // the focus ring surrounds the tile
            assertThat((String) links.nth(index).evaluate("e => getComputedStyle(e, '::after').outlineStyle"))
                    .isEqualTo("solid");
            page.keyboard().press("Tab");
            if ((Boolean) page.evaluate("() => document.activeElement.closest('.cen-more') !== null")) {
                page.keyboard().press("Tab");
            }
        }
        // the links to further articles stand between the areas, so the order of the tab key has them too
        page.locator(ROW + " .cen-teaser a").first().focus();
        page.keyboard().press("Enter");
        page.waitForURL(Pattern.compile("/news/"));
        assertThat(page.locator("h1")).hasText("SYN-NEWS Decision Point 3");
    }

    @Test
    void theImageOpensTheArticleAndTheTextCanBeSelected() {
        Page page = open(UiDevice.DESKTOP, HOME);
        Locator lead = page.locator(LEAD);
        lead.locator(".cen-teaser-text").scrollIntoViewIfNeeded();

        assertThat((Boolean) lead.locator(".cen-teaser-text p").evaluate("e => { const r = e.getBoundingClientRect();"
                + " return e.contains(document.elementFromPoint(r.left + 5, r.top + r.height / 2)); }")).isTrue();
        lead.locator(".cen-teaser-text p").dblclick(new Locator.DblclickOptions().setPosition(5, 10));
        assertThat((String) page.evaluate("() => getSelection().toString()")).isNotBlank();

        page.emulateMedia(new Page.EmulateMediaOptions().setReducedMotion(ReducedMotion.REDUCE));
        assertThat((String) lead.evaluate("e => getComputedStyle(e).transitionDuration")).isEqualTo("0s");

        Locator image = lead.locator(".cen-teaser-media");
        page.mouse().click(box(image, "left") + 40, box(image, "top") + 40);
        page.waitForURL(Pattern.compile("/news/" + CenNewsData.LEAD));
        assertThat(page.locator("h1")).hasText(CenNewsData.LEAD_TITLE);
    }
}
