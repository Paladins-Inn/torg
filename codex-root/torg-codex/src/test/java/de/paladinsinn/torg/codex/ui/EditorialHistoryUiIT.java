/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.ui;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import de.paladinsinn.torg.core.test.ui.LayoutRules;
import de.paladinsinn.torg.core.test.ui.Persona;
import de.paladinsinn.torg.core.test.ui.UiDevice;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/**
 * The history of a catalog entry in the editor (ADR-058, ADR-066): the tab loads the revisions when it opens, and the editor
 * opens the changed values with the keyboard. The page fits the device with the open entry.
 */
class EditorialHistoryUiIT extends CodexUiTestSupport {
    private static final Persona EDITOR = CodexPersonas.editor("history-ui", "core-rulebook");
    private static final String NAME = "SYN-UI history";

    @Autowired
    private JdbcTemplate jdbc;

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM torg_editorial_audit WHERE target_category = 'faction'");
        jdbc.update("DELETE FROM torg_faction WHERE name = ?", NAME);
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void anEditorOpensTheChangedValuesOfAnEntry(final UiDevice device) {
        Page page = open(EDITOR, device, "/admin/catalog/factions/new");
        page.waitForFunction("() => document.readyState === 'complete' && window.htmx"
                + " && document.getElementById('field-publications').tomselect"
                + " && document.getElementById('field-text').editorialEditor");
        page.fill("#field-name", NAME);
        page.fill("#field-slug", "syn-ui-history-" + device.name().toLowerCase(java.util.Locale.ROOT));
        page.click("#editorial-save");
        page.waitForSelector("#editorial-images");
        page.fill("#field-systemName", "SYN-UI archive");
        page.click("#editorial-save");
        page.waitForFunction("() => document.readyState === 'complete' && window.htmx"
                + " && document.getElementById('field-systemName').value === 'SYN-UI archive'");

        page.click("#editorial-tab-history");
        Locator entries = page.locator("details.torg-history-changes");
        assertThat(entries).hasCount(2);
        entries.first().locator("summary").focus();
        page.keyboard().press("Enter");

        Locator values = entries.first().locator("table.torg-history-values");
        LayoutRules.assertVisible(values);
        assertThat(values).containsText("SYN-UI archive");
        LayoutRules.assertNoHorizontalOverflow(page);
    }
}
