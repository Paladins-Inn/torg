/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.ui;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import de.paladinsinn.torg.core.test.ui.LayoutRules;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static de.paladinsinn.torg.core.test.ui.UiDevice.DESKTOP;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The tabs that load their content with htmx work with the keyboard as well as with the pointer (WCAG 2.1.1,
 * A11Y-13, ADR-021, ADR-058): Bootstrap shows a tab on a click and on the keys ArrowLeft, ArrowRight, Home, and End,
 * and the panel loads whenever the tab is shown, once.
 *
 * <p>The operative of handler A has the tabs Details, Briefings, and History; Briefings and History load lazily.
 * Home leads to Details, which has no lazy content, so it proves that the key moves back and shows the first
 * panel.</p>
 */
class LazyTabsUiIT extends DcisUiTestSupport {
    private static final String OPERATIVE = "/operative/" + DcisUiData.OPERATIVE_A1;
    private static final String DETAILS_TAB = "#dcis-tab-details";
    private static final String BRIEFINGS_TAB = "#dcis-tab-briefings";
    private static final String HISTORY_TAB = "#dcis-tab-history";
    private static final String BRIEFINGS_SLOT = "#dcis-briefings-slot";
    private static final String HISTORY_SLOT = "#dcis-history-slot";
    private static final String HISTORY = "#dcis-history";
    private static final String SELECTED = "aria-selected";
    private static final String TRUE = "true";

    @Test
    void arrowRightShowsTheNextTabAndLoadsItsPanel() {
        Page page = open(DcisPersonas.HANDLER_A, DESKTOP, OPERATIVE);
        assertThat(page.locator(BRIEFINGS_SLOT)).isEmpty();

        page.locator(DETAILS_TAB).focus();
        page.locator(DETAILS_TAB).press("ArrowRight");

        assertThat(page.locator(BRIEFINGS_TAB)).hasAttribute(SELECTED, TRUE);
        assertThat(page.locator(BRIEFINGS_SLOT)).not().isEmpty();
        LayoutRules.assertVisible(page.locator(BRIEFINGS_SLOT));
        assertThat(page.locator(HISTORY_SLOT)).isEmpty();
    }

    @Test
    void endShowsTheLastTabAndLoadsItsPanel() {
        Page page = open(DcisPersonas.HANDLER_A, DESKTOP, OPERATIVE);
        assertThat(page.locator(HISTORY_SLOT)).isEmpty();

        page.locator(DETAILS_TAB).focus();
        page.locator(DETAILS_TAB).press("End");

        assertThat(page.locator(HISTORY_TAB)).hasAttribute(SELECTED, TRUE);
        LayoutRules.assertVisible(page.locator(HISTORY));
        assertThat(page.locator(BRIEFINGS_SLOT)).isEmpty();
    }

    @Test
    void arrowLeftLoadsThePanelOnTheWayBackAndHomeShowsTheFirstTab() {
        Page page = open(DcisPersonas.HANDLER_A, DESKTOP, OPERATIVE);
        page.locator(DETAILS_TAB).focus();
        page.locator(DETAILS_TAB).press("End");
        LayoutRules.assertVisible(page.locator(HISTORY));

        page.locator(HISTORY_TAB).press("ArrowLeft");

        assertThat(page.locator(BRIEFINGS_TAB)).hasAttribute(SELECTED, TRUE);
        assertThat(page.locator(BRIEFINGS_SLOT)).not().isEmpty();

        page.locator(BRIEFINGS_TAB).press("Home");

        assertThat(page.locator(DETAILS_TAB)).hasAttribute(SELECTED, TRUE);
        assertThat(page.locator("#dcis-pane-details")).isVisible();
        // The panel that loaded stays loaded.
        assertThat(page.locator(HISTORY)).hasCount(1);
    }

    @Test
    void aClickStillLoadsThePanelAndShowingItAgainDoesNotLoadItAgain() {
        Page page = open(DcisPersonas.HANDLER_A, DESKTOP, OPERATIVE);
        AtomicInteger loads = new AtomicInteger();
        page.onRequest(request -> {
            if (request.url().endsWith("/history") && request.headers().containsKey("hx-request")) {
                loads.incrementAndGet();
            }
        });

        page.locator(HISTORY_TAB).click();
        LayoutRules.assertVisible(page.locator(HISTORY));
        page.locator(HISTORY_TAB).press("ArrowLeft");
        assertThat(page.locator(BRIEFINGS_TAB)).hasAttribute(SELECTED, TRUE);
        page.locator(BRIEFINGS_TAB).press("ArrowRight");
        assertThat(page.locator(HISTORY_TAB)).hasAttribute(SELECTED, TRUE);

        assertThat(page.locator(HISTORY)).hasCount(1);
        assertThat(loads.get()).isEqualTo(1);
    }

    @Test
    void theHistoryTabOfAnAnonymousVisitorLoadsWithTheKeyToo() {
        Page page = open(DcisPersonas.ANONYMOUS, DESKTOP, OPERATIVE);
        Locator details = page.locator(DETAILS_TAB);

        details.focus();
        details.press("ArrowRight");

        assertThat(page.locator(HISTORY_TAB)).hasAttribute(SELECTED, TRUE);
        LayoutRules.assertVisible(page.locator(HISTORY));
    }
}
