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

/**
 * A refused form in the browser (concept accessability.adoc, A11Y-16), one form per kind on all devices: a form with
 * inputs and a group of check boxes, and a form of the shared profile pages. The error summary takes the focus, its
 * links move the focus to the field, and the field is marked and described by its error text.
 */
class RefusedFormsUiIT extends DcisUiTestSupport {
    private static final String SUBMIT = "#dcis-main form[method='post'] button[type='submit'].btn-primary";

    private static void send(final Page page) {
        page.locator(SUBMIT).first().click();
        page.waitForLoadState();
    }

    private static void follow(final Page page, final String summary, final String field, final String focused) {
        page.locator(summary + " a[href='#" + field + "']").click();
        Locator target = page.locator(focused);
        assertThat(target).isFocused();
        assertThat(target).hasAttribute("aria-invalid", "true");
        assertThat(target).hasAccessibleDescription(java.util.regex.Pattern.compile(".*required.*"));
        LayoutRules.assertVisible(page.locator("#" + field + "-error"));
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void theLinksOfTheSummaryMoveTheFocusToTheInputOrTheGroup(final UiDevice device) {
        Page page = open(DcisPersonas.ORGA, device, "/missions/new");
        page.locator("#f-name").fill("");
        page.locator("#f-start").fill("2027-01-01");
        page.locator("#f-period-days").fill("3");
        page.locator("input[name='factions']:checked").all().forEach(Locator::uncheck);
        send(page);

        assertThat(page).hasTitle(java.util.regex.Pattern.compile("^Error: .*"));
        assertThat(page.locator("#dcis-errors")).isFocused();
        follow(page, "#dcis-errors", "f-name", "#f-name");
        follow(page, "#dcis-errors", "f-factions", "input[name='factions'] >> nth=0");
        LayoutRules.assertNoHorizontalOverflow(page);
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void theSharedProfileFormWorksTheSameWay(final UiDevice device) {
        Page page = open(DcisPersonas.HANDLER_B, device, "/user-profile/me");
        page.locator("#dcis-main a[href$='/edit']").click();
        page.locator("#torg-up-name").fill("");
        send(page);

        assertThat(page.locator("#torg-up-errors")).isFocused();
        follow(page, "#torg-up-errors", "torg-up-name", "#torg-up-name");
        LayoutRules.assertNoHorizontalOverflow(page);
    }
}
