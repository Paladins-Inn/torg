/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.ui;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import de.paladinsinn.torg.core.test.ui.LayoutRules;
import org.junit.jupiter.api.Test;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static de.paladinsinn.torg.core.test.ui.UiDevice.DESKTOP;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The errors of a refused DCIS form in a real browser (ADR-058, concept {@code accessability.adoc}, A11Y-16): the
 * summary has the focus after the page loads, the title starts with "Error:", an entry links to its field and moves the
 * focus there, the failing field is marked, required fields show "(required)", and the period picker names the error
 * at its fields. The error text has the dark red of the theme (A11Y-17).
 */
class FormErrorsUiIT extends DcisUiTestSupport {
    private static final String SUMMARY = "#dcis-errors";
    /** The dark red --dcis-invalid (#9a1b1b) of error texts and invalid fields. */
    private static final String INVALID = "rgb(154, 27, 27)";

    @Test
    void aRefusedOperativeFormFocusesTheSummaryThatLinksTheField() {
        Page page = open(DcisPersonas.HANDLER_A, DESKTOP, "/operative/new");
        assertThat(page.locator("label[for='f-name']")).containsText("(required)");
        assertThat(page.title()).doesNotStartWith("Error:");

        page.locator("#f-name").fill("");
        page.locator("form[enctype='multipart/form-data'] button[type='submit']").click();
        page.waitForLoadState();

        LayoutRules.assertVisible(page.locator(SUMMARY));
        assertThat(page.evaluate("() => document.activeElement.id")).isEqualTo("dcis-errors");
        assertThat(page.title()).startsWith("Error:");
        Locator name = page.locator("#f-name");
        assertThat(name).hasAttribute("aria-invalid", "true");
        assertThat(page.locator("#f-name-error").evaluate("el => getComputedStyle(el).color")).isEqualTo(INVALID);
        assertThat(name.evaluate("el => getComputedStyle(el).borderTopColor")).isEqualTo(INVALID);

        page.locator(SUMMARY + " a[data-dcis-error-field='f-name']").click();

        assertThat(page.evaluate("() => document.activeElement.id")).isEqualTo("f-name");
    }

    @Test
    void aPeriodOfZeroNamesTheErrorAtThePicker() {
        Page page = open(DcisPersonas.ORGA, DESKTOP, "/missions/new");
        page.locator("#f-name").fill("SYN-UI-A11y Mission");
        page.locator("#f-start").fill("2027-01-01");
        page.locator("#f-period-months").fill("0");
        page.locator("#f-period-weeks").fill("0");
        page.locator("#f-period-days").fill("0");

        page.locator("#dcis-main form button[type='submit']").last().click();
        page.waitForLoadState();

        assertThat(page.evaluate("() => document.activeElement.id")).isEqualTo("dcis-errors");
        Locator error = page.locator("#f-period-error");
        LayoutRules.assertVisible(error);
        assertThat(error).containsText("Enter a period of at least one day.");
        assertThat(page.locator("#f-period-months")).hasAttribute("aria-invalid", "true");
        assertThat(page.locator("#f-period-days")).hasAttribute("aria-describedby", "f-period-error");

        page.locator(SUMMARY + " a[data-dcis-error-field='f-period-months']").click();

        assertThat(page.evaluate("() => document.activeElement.id")).isEqualTo("f-period-months");
    }
}
