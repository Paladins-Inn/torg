/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.test.ui;

import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Page;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@UiTest
class LayoutRulesTest {
    private static FixtureServer server;
    private BrowserContext context;

    @BeforeAll
    static void startServer() {
        server = new FixtureServer();
    }

    @AfterAll
    static void stopServer() {
        server.close();
    }

    @AfterEach
    void closeContext() {
        if (context != null) {
            context.close();
        }
    }

    @Test
    void overflowIsDetected() {
        Page page = open("overflow.html", UiDevice.PHONE);

        assertThatThrownBy(() -> LayoutRules.assertNoHorizontalOverflow(page))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("scrolls sideways");
    }

    @Test
    void fittingPagePasses() {
        Page page = open("fits.html", UiDevice.PHONE);

        assertThatCode(() -> LayoutRules.assertNoHorizontalOverflow(page)).doesNotThrowAnyException();
    }

    @Test
    void elementInsideTheViewportPasses() {
        Page page = open("fits.html", UiDevice.PHONE);

        assertThatCode(() -> LayoutRules.assertInsideViewport(page.locator("#inside"))).doesNotThrowAnyException();
    }

    @Test
    void elementLeftOfTheViewportFails() {
        Page page = open("fits.html", UiDevice.PHONE);

        assertThatThrownBy(() -> LayoutRules.assertInsideViewport(page.locator("#outside-left")))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("outside the viewport");
    }

    @Test
    void elementRightOfTheViewportFails() {
        Page page = open("fits.html", UiDevice.PHONE);

        assertThatThrownBy(() -> LayoutRules.assertInsideViewport(page.locator("#outside-right")))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("outside the viewport");
    }

    @Test
    void tilesStackOnPhone() {
        Page page = open("tiles.html", UiDevice.PHONE);

        assertThatCode(() -> LayoutRules.assertColumns(page.locator(".tile"), 1)).doesNotThrowAnyException();
    }

    @Test
    void tilesSitSideBySideOnDesktop() {
        Page page = open("tiles.html", UiDevice.DESKTOP);

        assertThatCode(() -> LayoutRules.assertColumns(page.locator(".tile"), 3)).doesNotThrowAnyException();
    }

    @Test
    void columnsIgnoreAHiddenFirstTile() {
        Page page = open("tiles.html", UiDevice.TABLET);

        assertThatCode(() -> LayoutRules.assertColumns(page.locator(".tile"), 2)).doesNotThrowAnyException();
    }

    @Test
    void wrongColumnCountFails() {
        Page page = open("tiles.html", UiDevice.TABLET);

        assertThatThrownBy(() -> LayoutRules.assertColumns(page.locator(".tile"), 3))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("expected 3 columns but found 2");
    }

    @Test
    void absentElementPasses() {
        Page page = open("fits.html", UiDevice.DESKTOP);

        assertThatCode(() -> LayoutRules.assertAbsent(page.locator("#missing"))).doesNotThrowAnyException();
    }

    @Test
    void visibleElementFailsAbsent() {
        Page page = open("fits.html", UiDevice.DESKTOP);

        assertThatThrownBy(() -> LayoutRules.assertAbsent(page.locator("#present")))
                .isInstanceOf(AssertionError.class);
    }

    @Test
    void rulesWaitForSwappedContent() {
        Page page = open("swap.html", UiDevice.DESKTOP);

        assertThatCode(() -> LayoutRules.assertVisible(page.locator("#swapped"))).doesNotThrowAnyException();
    }

    @Test
    void anOverflowThatEndsWhilePageIsLaidOutPasses() {
        Page page = open("fits.html", UiDevice.PHONE);
        later(page, "document.body.style.width = '3000px'", "document.body.style.width = ''");

        assertThatCode(() -> LayoutRules.assertNoHorizontalOverflow(page)).doesNotThrowAnyException();
    }

    @Test
    void anElementThatMovesIntoTheViewportPasses() {
        Page page = open("fits.html", UiDevice.PHONE);
        String inside = "document.querySelector('#inside').style.transform = ";
        later(page, inside + "'translateX(-2000px)'", inside + "''");

        assertThatCode(() -> LayoutRules.assertInsideViewport(page.locator("#inside"))).doesNotThrowAnyException();
    }

    @Test
    void tilesThatFindTheirColumnsLatePass() {
        Page page = open("tiles.html", UiDevice.DESKTOP);
        String tile = "document.querySelector('.tile').style.transform = ";
        later(page, tile + "'translateX(7px)'", tile + "''");

        assertThatCode(() -> LayoutRules.assertColumns(page.locator(".tile"), 3)).doesNotThrowAnyException();
    }

    /** Breaks the layout now and repairs it after half a second, as a page does that is still loading. */
    private static void later(Page page, String breaking, String repairing) {
        page.evaluate("() => { " + breaking + "; setTimeout(() => { " + repairing + "; }, 500); }");
    }

    private Page open(String fixture, UiDevice device) {
        context = UiBrowser.shared().newContext(device);
        Page page = context.newPage();
        page.navigate(server.url(fixture));
        return page;
    }
}
