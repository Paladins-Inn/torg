/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.ui;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Request;
import de.paladinsinn.torg.core.test.ui.LayoutRules;
import de.paladinsinn.torg.core.test.ui.UiDevice;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static de.paladinsinn.torg.core.test.ui.UiDevice.DESKTOP;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The faction select box of the sidebar changes nothing by itself (WCAG 3.2.2, A11Y-34, ADR-058): the arrow keys move
 * through the options without a request and without a page load, and the visible button switches the faction. The
 * select box and the button lie inside the viewport on every device.
 */
class FactionSwitchUiIT extends DcisUiTestSupport {
    private static final String FACTIONS = "/factions";
    private static final String SIDEBAR_TOGGLE = "button[aria-controls='dcisSidebar']";
    private static final String MARKER = "same-document";
    /** How long the test waits for a request that must not come. */
    private static final double QUIET_MILLIS = 700;
    /** The tolerance of the vertical offset of two controls that share a row. */
    private static final double SAME_ROW = 8;

    @Test
    void theArrowKeysChangeTheOptionButNotThePage() {
        Page page = open(DcisPersonas.ANONYMOUS, DESKTOP, FACTIONS);
        String before = page.url();
        List<Request> posts = new CopyOnWriteArrayList<>();
        page.onRequest(request -> {
            if ("POST".equals(request.method())) {
                posts.add(request);
            }
        });
        // A page load of the browser would remove the marker.
        page.evaluate("() => { window.dcisMarker = '" + MARKER + "'; }");
        Locator select = page.locator(FACTION_SELECT);
        String initial = select.inputValue();

        select.focus();
        select.press("ArrowDown");
        select.press("ArrowUp");
        select.press("ArrowDown");
        page.waitForTimeout(QUIET_MILLIS);

        assertThat(page.url()).isEqualTo(before);
        assertThat(posts).isEmpty();
        assertThat(page.evaluate("() => window.dcisMarker")).isEqualTo(MARKER);
        assertThat(select.inputValue()).as("the option moved with the keys").isNotEqualTo(initial);
    }

    @Test
    void theButtonSwitchesTheFactionAndKeepsThePage() {
        Page page = open(DcisPersonas.ANONYMOUS, DESKTOP, FACTIONS);
        Locator select = page.locator(FACTION_SELECT);
        String initial = select.inputValue();
        select.focus();
        select.press("ArrowDown");
        String chosen = select.inputValue();
        assertThat(chosen).isNotEqualTo(initial);

        page.waitForResponse(response -> response.url().endsWith("/faction")
                && "POST".equals(response.request().method()), () -> page.locator(FACTION_SWITCH).click());
        page.waitForLoadState();

        assertThat(page.url()).endsWith(FACTIONS);
        assertThat(page.locator(FACTION_SELECT).inputValue()).isEqualTo(chosen);
    }

    @Test
    void theSwitchButtonHasATextAndTheKeyboardReachesIt() {
        Page page = open(DcisPersonas.ANONYMOUS, DESKTOP, FACTIONS);
        Locator button = page.locator(FACTION_SWITCH);

        assertThat(button).hasText("Switch");
        assertThat(button).hasAttribute("type", "submit");
        page.locator(FACTION_SELECT).focus();
        page.keyboard().press("Tab");
        assertThat(button).isFocused();
    }

    @ParameterizedTest(name = "the faction select box and its button fit the {0}")
    @EnumSource(UiDevice.class)
    void theSelectBoxAndTheButtonFitTheDevice(final UiDevice device) {
        Page page = open(DcisPersonas.ANONYMOUS, device, FACTIONS);
        if (device != DESKTOP) {
            // The sidebar is an off-canvas panel on a phone and a tablet.
            page.locator(SIDEBAR_TOGGLE).click();
            // The panel slides in; its position is final when Bootstrap has removed the class "showing".
            page.locator("#dcisSidebar.show:not(.showing)").waitFor();
        }

        LayoutRules.assertInsideViewport(page.locator(FACTION_SELECT));
        LayoutRules.assertInsideViewport(page.locator(FACTION_SWITCH));
        // The select box and the button share one row.
        double select = page.locator(FACTION_SELECT).boundingBox().y;
        double button = page.locator(FACTION_SWITCH).boundingBox().y;
        assertThat(Math.abs(select - button)).isLessThan(SAME_ROW);
        LayoutRules.assertNoHorizontalOverflow(page);
    }
}
