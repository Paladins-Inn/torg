/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.test.ui;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.TimeoutError;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/**
 * Rules on a rendered page that the UI tests assert instead of comparing screenshots (ADR-058).
 *
 * <p>Every rule waits up to five seconds, like the assertions of Playwright, so it suits content that htmx swaps in and
 * a page that is not laid out completely yet. A rule that is still broken then throws an {@link AssertionError}.</p>
 */
public final class LayoutRules {
    /** How long a rule on the layout waits, the same time as the assertions of Playwright. */
    private static final double TIMEOUT_MILLIS = 5_000;

    private LayoutRules() {
    }

    /**
     * Asserts that the page does not scroll sideways. The viewport width is the width of the document without a
     * vertical scroll bar ({@code document.documentElement.clientWidth}).
     *
     * @param page the rendered page
     */
    public static void assertNoHorizontalOverflow(Page page) {
        await(page, () -> overflowOf(page));
    }

    private static String overflowOf(Page page) {
        List<?> widths = (List<?>) page.evaluate(
                "() => [document.documentElement.scrollWidth, document.documentElement.clientWidth]");
        double scrollWidth = ((Number) widths.get(0)).doubleValue();
        double viewportWidth = ((Number) widths.get(1)).doubleValue();
        return scrollWidth <= viewportWidth ? null : "The page scrolls sideways: its content is " + scrollWidth
                + " px wide, the viewport " + viewportWidth + " px.";
    }

    /**
     * Asserts that the element is visible and lies horizontally inside the viewport, so it can be used without
     * scrolling sideways. The viewport width is the one of {@link #assertNoHorizontalOverflow(Page)}.
     *
     * @param element the element, for example a form field
     */
    public static void assertInsideViewport(Locator element) {
        assertVisible(element);
        await(element.page(), () -> outsideOf(element));
    }

    private static String outsideOf(Locator element) {
        List<?> edges = (List<?>) element.evaluate(
                "e => { const r = e.getBoundingClientRect();"
                        + " return [r.left, r.right, document.documentElement.clientWidth]; }");
        double left = ((Number) edges.get(0)).doubleValue();
        double right = ((Number) edges.get(1)).doubleValue();
        double viewportWidth = ((Number) edges.get(2)).doubleValue();
        return left >= 0 && right <= viewportWidth ? null : "The element " + element
                + " lies outside the viewport: it spans " + left + " px to " + right + " px, the viewport 0 px to "
                + viewportWidth + " px.";
    }

    /**
     * Asserts the number of columns in which the visible tiles sit. The rule waits for the first visible tile; the
     * columns are the distinct left offsets of the visible tiles.
     *
     * @param tiles    the tiles, for example the tiles of a list page
     * @param expected the expected number of columns
     */
    public static void assertColumns(Locator tiles, int expected) {
        assertVisible(tiles.filter(new Locator.FilterOptions().setVisible(true)).first());
        await(tiles.page(), () -> wrongColumnsOf(tiles, expected));
    }

    private static String wrongColumnsOf(Locator tiles, int expected) {
        int columns = ((Number) tiles.evaluateAll(
                "els => new Set(els.filter(e => e.checkVisibility())"
                        + ".map(e => Math.round(e.getBoundingClientRect().left))).size")).intValue();
        return columns == expected ? null : "The tiles " + tiles + ": expected " + expected + " columns but found "
                + columns + ".";
    }

    /** Measures again until the rule holds; fails with the last measurement. The rule returns null if it holds. */
    private static void await(Page page, Supplier<String> rule) {
        AtomicReference<String> broken = new AtomicReference<>();
        try {
            page.waitForCondition(() -> {
                broken.set(rule.get());
                return broken.get() == null;
            }, new Page.WaitForConditionOptions().setTimeout(TIMEOUT_MILLIS));
        } catch (TimeoutError timeout) {
            throw new AssertionError(broken.get(), timeout);
        }
    }

    /**
     * Asserts that the element is visible, waiting for it like Playwright does.
     *
     * @param element the element
     */
    public static void assertVisible(Locator element) {
        assertThat(element).isVisible();
    }

    /**
     * Asserts that the page holds no matching element, waiting for it to go like Playwright does. An element that
     * is only hidden fails, because its content still reached the browser.
     *
     * @param element the element
     */
    public static void assertAbsent(Locator element) {
        assertThat(element).hasCount(0);
    }
}
