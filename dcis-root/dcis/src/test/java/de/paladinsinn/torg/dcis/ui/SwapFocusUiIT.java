/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.ui;

import com.microsoft.playwright.Page;
import de.paladinsinn.torg.core.test.ui.LayoutRules;
import org.junit.jupiter.api.Test;

import java.util.regex.Pattern;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static de.paladinsinn.torg.core.test.ui.UiDevice.DESKTOP;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The focus after HTMX swaps with the keyboard (ADR-021, ADR-058, concept {@code accessability.adoc}, A11Y-18): a
 * pager link, the view toggle, a month link, and the filter of the history keep the focus after the swap, and a link
 * that is gone hands it to the heading of the updated region. The shared profile list is no live region and announces
 * the number of profiles found (A11Y-20).
 */
class SwapFocusUiIT extends DcisUiTestSupport {
    private static final String ACTIVE_ID = "() => document.activeElement.id";

    private static void activate(final Page page, final String selector) {
        page.locator(selector).focus();
        page.keyboard().press("Enter");
    }

    @Test
    void aPagerLinkKeepsTheFocusAndAVanishedOneHandsItToTheHeading() {
        Page page = open(DcisPersonas.ANONYMOUS, DESKTOP, "/operative");
        LayoutRules.assertVisible(page.locator("#dcis-results-pager-page-2"));

        activate(page, "#dcis-results-pager-page-2");
        page.waitForURL(url -> url.contains("page=2"));
        assertThat(page.locator("#dcis-results-pager-page-2")).hasAttribute("aria-current", "page");
        assertThat(page.evaluate(ACTIVE_ID)).isEqualTo("dcis-results-pager-page-2");

        // On the first page the link to the previous page is gone: the heading of the list takes the focus.
        activate(page, "#dcis-results-pager-previous");
        page.waitForURL(url -> url.contains("page=1"));
        assertThat(page.locator("#dcis-results-pager-previous")).hasCount(0);
        assertThat(page.evaluate("() => document.activeElement.tagName + ' '"
                + " + !!document.activeElement.closest('#dcis-results')")).isEqualTo("H2 true");
    }

    @Test
    void theViewToggleAndTheMonthLinksKeepTheFocus() {
        Page page = open(DcisPersonas.HANDLER_A, DESKTOP, "/");
        LayoutRules.assertVisible(page.locator("#dcis-home-briefings-view-calendar"));

        activate(page, "#dcis-home-briefings-view-calendar");
        assertThat(page.locator("#dcis-home-briefings-month-next")).hasCount(1);
        assertThat(page.evaluate(ACTIVE_ID)).isEqualTo("dcis-home-briefings-view-calendar");

        String month = page.locator("#dcis-home-briefings nav strong").textContent();
        activate(page, "#dcis-home-briefings-month-next");
        assertThat(page.locator("#dcis-home-briefings nav strong")).not().hasText(month);
        assertThat(page.evaluate(ACTIVE_ID)).isEqualTo("dcis-home-briefings-month-next");
    }

    @Test
    void theFilterOfTheHistoryKeepsTheFocus() {
        Page page = open(DcisPersonas.COMMANDER, DESKTOP, "/reports/" + DcisUiData.REPORT);
        page.locator("#dcis-tab-history").click();
        LayoutRules.assertVisible(page.locator("#dcis-history-apply"));
        page.evaluate("() => { window.dcisSwapped = false; document.addEventListener('htmx:after:swap',"
                + " () => { window.dcisSwapped = true; }); }");

        activate(page, "#dcis-history-apply");
        page.waitForFunction("() => window.dcisSwapped === true");

        assertThat(page.evaluate(ACTIVE_ID)).isEqualTo("dcis-history-apply");
    }

    @Test
    void theProfileListIsNoLiveRegionAndAnnouncesTheNumberFound() {
        Page page = open(DcisPersonas.ADMIN, DESKTOP, "/user-profile");
        assertThat(page.locator("#torg-up-results")).not().hasAttribute("aria-live", Pattern.compile(".*"));
        assertThat(page.locator("[aria-live]")).hasCount(1);

        page.locator("#torg-up-text").fill(DcisPersonas.HANDLER_A.userName());
        page.locator("#torg-up-text").press("Enter");
        page.waitForURL(url -> url.contains("text="));

        assertThat(page.locator("#dcis-live")).hasText(Pattern.compile("^\\d+ user profiles found$"));
    }
}
