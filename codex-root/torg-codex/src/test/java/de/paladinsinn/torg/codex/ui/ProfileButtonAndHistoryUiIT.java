/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.ui;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.BoundingBox;
import de.paladinsinn.torg.core.test.ui.LayoutRules;
import de.paladinsinn.torg.core.test.ui.Persona;
import de.paladinsinn.torg.core.test.ui.UiDevice;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static de.paladinsinn.torg.core.test.ui.UiDevice.DESKTOP;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * The profile button and the notification history of the Torg Codex in a real browser (ADR-024, ADR-058): the bell
 * stands directly at the right of the profile button and both together are as wide as the button below them on every
 * device, in the reader and in the administration; the button shows the name of the user profile; and a message shows
 * as a toast and in the history until the sign-out.
 */
class ProfileButtonAndHistoryUiIT extends CodexUiTestSupport {
    private static final Persona EDITOR = CodexPersonas.editor("bell-ui-editor", "bell-ui-a");
    private static final String READER_PROFILE = "#codex-own-profile";
    private static final String ROW_BELL = "[data-torg-profile-row] [data-notification-bell]";
    private static final String BELL_BUTTON = ROW_BELL + " .torg-bell-button";
    private static final String TOP_BELL = ".codex-top-bar [data-notification-bell]";
    private static final String ENTRIES = " [data-notification-entry]";
    private static final double TOLERANCE = 0.5;

    private static void openSidebar(final Page page, final UiDevice device, final String sidebar) {
        if (device != DESKTOP) {
            page.locator("button[aria-controls='" + sidebar + "']").click();
            page.locator("#" + sidebar + ".show:not(.showing)").waitFor();
        }
        page.locator(BELL_BUTTON).scrollIntoViewIfNeeded();
    }

    private static void assertRow(final Page page, final String profileButton, final String other) {
        BoundingBox profile = page.locator(profileButton).boundingBox();
        BoundingBox bell = page.locator(BELL_BUTTON).boundingBox();
        BoundingBox button = page.locator(other).boundingBox();

        assertThat(bell.x).isCloseTo(profile.x + profile.width, within(TOLERANCE));
        assertThat(bell.y).isCloseTo(profile.y, within(TOLERANCE));
        assertThat(bell.height).isCloseTo(profile.height, within(TOLERANCE));
        assertThat(profile.x).isCloseTo(button.x, within(TOLERANCE));
        assertThat(profile.width + bell.width).isCloseTo(button.width, within(TOLERANCE));
        assertThat(page.locator(profileButton)).hasAccessibleName(EDITOR.displayName() + " (open my profile)");
        LayoutRules.assertNoHorizontalOverflow(page);
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void theBellOfTheReaderStandsBesideTheProfileButtonAndBothAreAsWideAsSignOut(final UiDevice device) {
        Page page = open(EDITOR, device, "/");
        page.evaluate("() => TorgMessages.show({severity: 'success', title: 'Done', text: 'It worked.'})");
        if (device == DESKTOP) {
            assertThat(page.locator(TOP_BELL)).isHidden();
        } else {
            page.locator(TOP_BELL + " .torg-bell-button").click();
            LayoutRules.assertInsideViewport(page.locator(TOP_BELL + " .torg-bell-menu"));
            assertThat(page.locator(TOP_BELL + ENTRIES)).hasCount(1);
            page.keyboard().press("Escape");
        }
        openSidebar(page, device, "codexSidebar");

        assertRow(page, READER_PROFILE, ".codex-sidebar a[href='/logout']");

        page.evaluate("() => TorgMessages.show({severity: 'info', text: 'Unread.'})");
        assertThat(page.locator(BELL_BUTTON + " .torg-bell-unread")).isVisible();
        BoundingBox bell = page.locator(BELL_BUTTON).boundingBox();
        // The unread badge sits on the corner of the bell and does not widen it.
        BoundingBox badge = page.locator(BELL_BUTTON + " .torg-bell-unread").boundingBox();
        assertThat(bell.width).isLessThan(48);
        assertThat(badge.x + badge.width).isGreaterThan(bell.x + bell.width);
        assertThat(badge.y).isLessThan(bell.y);

        page.locator(BELL_BUTTON).click();
        LayoutRules.assertInsideViewport(page.locator(ROW_BELL + " .torg-bell-menu"));
        assertThat(page.locator(ROW_BELL + ENTRIES).last()).containsText("It worked.");
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void theAdministrationHasTheSameRow(final UiDevice device) {
        Page page = open(EDITOR, device, "/admin");
        openSidebar(page, device, "adminSidebar");

        assertRow(page, "#admin-editor", "#adminSidebar a.btn-warning[href='/']");
    }

    @Test
    void aNewNameOfTheProfileShowsOnTheNextPageOfTheReaderAndTheAdministration() {
        Persona renamed = CodexPersonas.editor("bell-ui-renamed", "bell-ui-a");
        Page page = open(renamed, DESKTOP, "/");
        assertThat(page.locator(READER_PROFILE)).containsText(renamed.displayName());

        page.locator(READER_PROFILE).click();
        page.locator("#codex-main a[href$='/edit']").click();
        page.locator("#torg-up-name").fill("SYN-UI-New Name");
        page.locator("#torg-up-name").press("Enter");
        page.waitForURL(url -> !url.endsWith("/edit"));

        assertThat(page.locator(READER_PROFILE)).containsText("SYN-UI-New Name");
        page.navigate(url("/admin"));
        assertThat(page.locator("#admin-editor")).containsText("SYN-UI-New Name");
    }

    @Test
    void aMessageIsAToastAndAnEntryOfTheHistoryUntilTheSignOut() {
        // The entry does not exist, so the page shows its message as a toast too.
        Page page = open(EDITOR, DESKTOP, "/admin/catalog/spells/00000000-0000-4000-8000-00000000be11");
        Locator toast = page.locator("#admin-toast-container .torg-toast-warning");
        assertThat(toast).containsText("The entry does not exist or is outside your editorial scope.");
        assertThat(page.locator("#admin-main .alert")).containsText("The entry does not exist");

        // The reader and the administration share the history of the tab; the keyboard reaches and opens it.
        page.navigate(url("/"));
        assertThat(page.locator(BELL_BUTTON)).hasAccessibleName("Notifications (1 unread)");
        page.locator(READER_PROFILE).focus();
        page.keyboard().press("Tab");
        assertThat(page.locator(BELL_BUTTON)).isFocused();
        page.keyboard().press("Enter");
        assertThat(page.locator(ROW_BELL + ENTRIES)).containsText("Not found");
        page.keyboard().press("Escape");
        assertThat(page.locator(BELL_BUTTON)).isFocused();

        page.locator(".codex-sidebar a[href='/logout']").click();
        page.locator("#codex-main form[action='/logout'] button").click();
        page.waitForLoadState();
        page.navigate(url("/"));
        assertThat(page.locator("[data-notification-bell]")).hasCount(0);
        assertThat(page.evaluate("() => sessionStorage.getItem('torg.codex.notificationHistory')")).isNull();
    }
}
