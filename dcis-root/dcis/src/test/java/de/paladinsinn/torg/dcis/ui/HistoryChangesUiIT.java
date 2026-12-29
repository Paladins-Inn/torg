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
 * The changed values of a history entry (ADR-053, ADR-058, ADR-066): a reader opens them at the entry, with the keyboard
 * alone, and sees the fields that the reader sees on the data object. The page fits the device with the open entry.
 */
class HistoryChangesUiIT extends DcisUiTestSupport {
    private static final String OPERATIVE = "/operative/" + DcisUiData.OPERATIVE_A1;
    private static final String CHANGES = "details.torg-history-changes";
    private static final String VALUES = "table.torg-history-values";
    private static final String NOTES = "SYN-UI internal remark";

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void aReaderOpensTheChangedValuesOfAnEntry(final UiDevice device) {
        String occupation = "SYN-UI occupation " + device;
        Page page = open(DcisPersonas.ORGA, device, OPERATIVE + "/edit");
        page.locator("#f-occupation").fill(occupation);
        page.locator("#f-notes").fill(NOTES + " " + device);
        page.locator("#dcis-main form button[type=submit]").first().click();
        page.waitForURL(target -> !target.contains("/edit"));

        Locator orga = openNewestEntry(page);
        assertThat(orga).containsText(occupation);
        assertThat(orga).containsText(NOTES + " " + device);
        LayoutRules.assertNoHorizontalOverflow(page);

        Locator visitor = openNewestEntry(open(DcisPersonas.ANONYMOUS, device, OPERATIVE));
        assertThat(visitor).containsText(occupation);
        assertThat(visitor).not().containsText(NOTES);
    }

    private static Locator openNewestEntry(final Page page) {
        page.locator("#dcis-tab-history").click();
        Locator details = page.locator(CHANGES).first();
        LayoutRules.assertVisible(details);
        LayoutRules.assertAbsent(page.locator(VALUES));

        details.locator("summary").focus();
        page.keyboard().press("Enter");

        Locator values = details.locator(VALUES);
        LayoutRules.assertVisible(values);
        assertThat(details.locator("summary")).isFocused();
        return values;
    }
}
