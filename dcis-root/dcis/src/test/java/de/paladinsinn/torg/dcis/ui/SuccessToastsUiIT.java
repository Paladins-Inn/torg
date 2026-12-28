/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.ui;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import de.paladinsinn.torg.core.test.ui.LayoutRules;
import de.paladinsinn.torg.core.test.ui.UiDevice;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The toast after a successful action in the browser (ADR-024), one page per mechanism on all devices: the redirect of
 * a DCIS form, the redirect of the shared profile pages, and an entry that HTMX adds to a history. Each action shows
 * one toast, which is also in the list behind the bell, and neither a reload nor the back button repeats it.
 */
class SuccessToastsUiIT extends DcisUiTestSupport {
    private static final String TOASTS = "#dcis-toast-container .torg-toast-success";
    private static final String ENTRIES = "#dcisSidebar [data-notification-bell] [data-notification-entry]";
    private static final String SUBMIT = "#dcis-main form[method='post'] button[type='submit'].btn-primary";

    private static void assertShownOnce(final Page page, final String text) {
        Locator toast = page.locator(TOASTS);
        assertThat(toast).hasCount(1);
        assertThat(toast).containsText(text);
        LayoutRules.assertInsideViewport(toast);
        assertThat(page.locator("[data-torg-message]")).hasCount(0);
        // The closed sidebar of a small screen holds the list as well.
        assertThat(page.locator(ENTRIES)).hasCount(1);
        assertThat(page.locator(ENTRIES)).containsText(text);
        assertThat(page.url()).doesNotContain("notice=").doesNotContain("profile-message=");
    }

    private void assertNotRepeated(final Page page) {
        page.reload();
        assertThat(page.locator(TOASTS)).hasCount(0);
        page.navigate(url("/missions"));
        page.goBack();
        page.waitForLoadState();
        assertThat(page.locator(TOASTS)).hasCount(0);
        assertThat(page.locator(ENTRIES)).hasCount(1);
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void aSavedFormOfTheDcisShowsOneToast(final UiDevice device) {
        Page page = open(DcisPersonas.HANDLER_A, device, "/operative/" + DcisUiData.OPERATIVE_A1 + "/edit");
        page.locator("#f-occupation").fill("SYN-UI Courier " + device);
        page.locator(SUBMIT).first().click();
        page.waitForURL(target -> !target.contains("/edit"));

        assertShownOnce(page, "The operative is saved.");
        LayoutRules.assertNoHorizontalOverflow(page);
        assertNotRepeated(page);
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void aSavedProfileShowsOneToast(final UiDevice device) {
        Page page = open(DcisPersonas.JUDGE, device, "/user-profile/me");
        page.locator("#dcis-main a[href$='/edit']").click();
        page.locator("#torg-up-name").fill("SYN-UI Judge " + device);
        page.locator(SUBMIT).first().click();
        page.waitForURL(target -> !target.contains("/edit"));

        assertShownOnce(page, "The profile is saved.");
        LayoutRules.assertNoHorizontalOverflow(page);
        assertNotRepeated(page);
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void anEntryAddedToTheHistoryInPlaceShowsOneToast(final UiDevice device) {
        Page page = open(DcisPersonas.HANDLER_A, device, "/operative/" + DcisUiData.OPERATIVE_A2);
        page.locator("#dcis-tab-history").click();
        page.locator("#dcis-history-add-data").fill("SYN-UI entry " + device);
        page.locator("#dcis-history-add-submit").click();

        assertThat(page.locator("#dcis-history")).containsText("SYN-UI entry " + device);
        assertShownOnce(page, "The entry is added to the history.");
        assertThat(page.locator("#dcis-history .alert-success")).hasCount(0);
    }
}
