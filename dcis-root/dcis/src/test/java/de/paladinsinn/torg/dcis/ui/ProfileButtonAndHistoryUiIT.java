/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.ui;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.BoundingBox;
import de.paladinsinn.torg.core.test.ui.LayoutRules;
import de.paladinsinn.torg.core.test.ui.UiDevice;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static de.paladinsinn.torg.core.test.ui.UiDevice.DESKTOP;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * The profile button and the notification history of the DCIS in a real browser (ADR-024, ADR-058): the bell stands
 * directly at the right of the profile button and both together are as wide as <b>Log out</b> on every device, the
 * button shows the name of the user profile, and a message shows as a toast and in the history until the sign-out.
 */
class ProfileButtonAndHistoryUiIT extends DcisUiTestSupport {
    private static final String PROFILE = "#dcis-own-profile";
    private static final String BELL = "#dcisSidebar [data-notification-bell]";
    private static final String BELL_BUTTON = BELL + " .torg-bell-button";
    private static final String TOP_BELL = ".dcis-top-bar [data-notification-bell]";
    private static final String ENTRIES = " [data-notification-entry]";
    private static final double TOLERANCE = 0.5;

    private static void openSidebar(final Page page, final UiDevice device) {
        if (device != DESKTOP) {
            page.locator("button[aria-controls='dcisSidebar']").click();
            page.locator("#dcisSidebar.show:not(.showing)").waitFor();
        }
        page.locator(PROFILE).scrollIntoViewIfNeeded();
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void theBellStandsBesideTheProfileButtonAndBothAreAsWideAsLogOut(final UiDevice device) {
        Page page = open(DcisPersonas.HANDLER_A, device, NOT_FOUND_HOME);
        LayoutRules.assertVisible(page.locator(NOT_FOUND_NOTICE));
        LayoutRules.assertNoHorizontalOverflow(page);
        if (device == DESKTOP) {
            assertThat(page.locator(TOP_BELL)).isHidden();
        } else {
            // On small screens the bell of the top bar stays in reach without the sidebar.
            page.locator(TOP_BELL + " .torg-bell-button").click();
            LayoutRules.assertInsideViewport(page.locator(TOP_BELL + " .torg-bell-menu"));
            assertThat(page.locator(TOP_BELL + ENTRIES)).hasCount(1);
            page.keyboard().press("Escape");
        }
        openSidebar(page, device);

        BoundingBox profile = page.locator(PROFILE).boundingBox();
        BoundingBox bell = page.locator(BELL_BUTTON).boundingBox();
        BoundingBox logout = page.locator(LOGOUT_FORM + " button[type='submit']").boundingBox();

        assertThat(bell.x).isCloseTo(profile.x + profile.width, within(TOLERANCE));
        assertThat(bell.y).isCloseTo(profile.y, within(TOLERANCE));
        assertThat(bell.height).isCloseTo(profile.height, within(TOLERANCE));
        assertThat(profile.x).isCloseTo(logout.x, within(TOLERANCE));
        assertThat(profile.width + bell.width).isCloseTo(logout.width, within(TOLERANCE));
        assertThat(page.locator(PROFILE)).hasAccessibleName(DcisPersonas.HANDLER_A.displayName() + " (open my profile)");

        page.evaluate("() => TorgMessages.show({severity: 'info', text: 'Unread.'})");
        assertThat(page.locator(BELL_BUTTON + " .torg-bell-unread")).isVisible();
        bell = page.locator(BELL_BUTTON).boundingBox();
        // The unread badge sits on the corner of the bell and does not widen it.
        BoundingBox badge = page.locator(BELL_BUTTON + " .torg-bell-unread").boundingBox();
        assertThat(bell.width).isLessThan(48);
        assertThat(badge.x + badge.width).isGreaterThan(bell.x + bell.width);
        assertThat(badge.y).isLessThan(bell.y);

        page.locator(BELL_BUTTON).click();
        Locator menu = page.locator(BELL + " .torg-bell-menu");
        LayoutRules.assertInsideViewport(menu);
        assertThat(page.locator(BELL + ENTRIES).last()).containsText("does not exist");
        LayoutRules.assertNoHorizontalOverflow(page);
    }

    @Test
    void aNewNameOfTheProfileShowsOnTheNextPage() {
        Page page = open(DcisPersonas.HANDLER_B, DESKTOP, "/user-profile/me");
        page.locator("#dcis-main a[href$='/edit']").click();
        page.locator("#dcis-main input[name='name']").fill("SYN-UI-Renamed Handler");
        page.locator("#dcis-main input[name='name']").press("Enter");
        page.waitForURL(url -> !url.endsWith("/edit"));

        assertThat(page.locator(PROFILE)).containsText("SYN-UI-Renamed Handler");
        page.navigate(url("/operative"));
        assertThat(page.locator(PROFILE)).containsText("SYN-UI-Renamed Handler");
    }

    @Test
    void aMessageIsAToastAndAnEntryOfTheHistoryUntilTheSignOut() {
        Page page = open(DcisPersonas.HANDLER_A, DESKTOP, NOT_FOUND_HOME);
        LayoutRules.assertVisible(page.locator(NOT_FOUND_NOTICE));
        assertThat(page.locator(BELL_BUTTON)).hasAccessibleName("Notifications (1 unread)");

        // The history is reached and read with the keyboard only, and it survives the next page.
        page.navigate(url("/operative"));
        page.locator(PROFILE).focus();
        page.keyboard().press("Tab");
        assertThat(page.locator(BELL_BUTTON)).isFocused();
        page.keyboard().press("Enter");
        assertThat(page.locator(BELL + ENTRIES)).hasCount(1);
        assertThat(page.locator(BELL + ENTRIES)).containsText("Information");
        assertThat(page.locator(BELL_BUTTON)).hasAccessibleName("Notifications");
        page.keyboard().press("Escape");
        assertThat(page.locator(BELL_BUTTON)).isFocused();

        page.locator(LOGOUT_FORM + " button[type='submit']").click();
        page.waitForLoadState();
        page.navigate(url("/"));
        assertThat(page.locator("[data-notification-bell]")).hasCount(0);
        assertThat(page.evaluate("() => sessionStorage.getItem('torg.dcis.notificationHistory')")).isNull();
    }

    @Test
    void anErrorPageShowsItsMessageAsAToastToo() {
        Page page = open(DcisPersonas.HANDLER_A, DESKTOP, "/notes-to-operatives/new");
        String text = page.locator("#dcis-main p").first().textContent();

        Locator toast = page.locator("#dcis-toast-container .torg-toast-warning");
        assertThat(toast).containsText(text);
        assertThat(toast).containsText(page.locator("#dcis-main h1").textContent());
        assertThat(page.locator(BELL + ENTRIES)).containsText(text);
    }
}
