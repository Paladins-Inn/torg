/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.ui;

import com.microsoft.playwright.Page;
import de.paladinsinn.torg.core.test.ui.Persona;
import de.paladinsinn.torg.core.test.ui.UiDevice;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;

import java.util.UUID;

import static de.paladinsinn.torg.codex.web.admin.EditorialTestSupport.fixtureId;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.AFTER_TEST_CLASS;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.BEFORE_TEST_CLASS;

/**
 * The editorial form with Playwright (ADR-058): required fields carry a visible marker and {@code required}, a failed
 * save names its errors at the fields with {@code aria-invalid}, puts "Error: " into the title, and focuses the
 * summary (A11Y-16); the preview is no live region and announces a short message (A11Y-20); the searchable select
 * boxes of Tom Select get the accessible additions of the shared script {@code /torg/js/searchable-selects.js}
 * (A11Y-32). An editor of two publications signs in through the real OIDC sign-in; the saved record stays unchanged.
 */
@Sql(scripts = {"/sql/editorial-suite-forms-ui.sql", "/sql/editorial-fixture-keys.sql",
        "/sql/editorial-catalog-seed.sql"}, executionPhase = BEFORE_TEST_CLASS)
@Sql(scripts = {"/sql/editorial-suite-forms-ui.sql", "/sql/editorial-fixture-keys.sql",
        "/sql/editorial-tags-cleanup.sql", "/sql/editorial-created-cleanup.sql",
        "/sql/editorial-catalog-cleanup.sql"}, executionPhase = AFTER_TEST_CLASS)
class EditorialFormsUiIT extends CodexUiTestSupport {
    private static final String SUITE = "forms-ui";
    private static final String A = SUITE + "-a";
    private static final String B = SUITE + "-b";
    /** The fixture spell of publication A whose text depends on publication B. */
    private static final UUID SPELL = fixtureId(SUITE, 7);
    private static final Persona EDITOR_A_B = CodexPersonas.editor(SUITE + "-editor", A, B);

    private static final String PUBLICATIONS = "document.getElementById('field-publications')";
    private static final String SEARCH = PUBLICATIONS + ".tomselect.control_input";
    private static final String LIVE = "document.getElementById('codex-live').textContent";

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void theFormMarksRequiredAndInvalidFieldsAndFocusesTheErrors() {
        String saved = savedName();
        Page page = open(EDITOR_A_B, UiDevice.DESKTOP, "/admin/catalog/spells/" + SPELL);
        ready(page);

        // A11Y-16: a visible marker and the required state; the server checks the form (novalidate).
        assertThat(js(page, "document.querySelector('label[for=\"field-name\"] .codex-required').textContent"))
                .isEqualTo("(required)");
        assertThat(js(page, "document.getElementById('field-name').required"
                + " && document.getElementById('editorial-form').noValidate")).isEqualTo("true");
        assertThat(js(page, "document.title.startsWith('Error: ')")).isEqualTo("false");

        // A11Y-32: the search field of Tom Select names the chosen entry, keeps the description, and is required.
        assertThat(js(page, SEARCH + ".getAttribute('aria-required')")).isEqualTo("true");
        assertThat(js(page, "document.getElementById(" + SEARCH + ".getAttribute('aria-labelledby').split(' ')"
                + ".pop()).textContent")).isEqualTo("Editorial 1 (" + A + ")");
        assertThat(js(page, SEARCH + ".getAttribute('aria-describedby').split(' ').pop()"))
                .isEqualTo(js(page, PUBLICATIONS + ".tomselect.inputId") + "-ts-hint");
        assertThat(js(page, PUBLICATIONS + ".tomselect.control.querySelector('.remove').getAttribute('aria-label')"))
                .isEqualTo("Remove Editorial 1 (" + A + ")");
        run(page, SEARCH + ".focus()");
        page.keyboard().type("Editorial");
        // The shared script announces the number of matches through the live region of the layout.
        await(page, LIVE + " === 'Matching entries: 1'");
        page.keyboard().press("Escape");

        // A11Y-20: the preview is no live region; a preview announces a short message instead.
        assertThat(js(page, "document.getElementById('editorial-preview').hasAttribute('aria-live')"))
                .isEqualTo("false");
        page.click("#editorial-preview-button");
        await(page, "document.querySelector('#editorial-preview .editorial-preview-card') !== null");
        await(page, LIVE + " === 'Preview updated.'");

        // A refused preview marks the field: aria-invalid on the text area and on the input of the editor.
        run(page, "document.getElementById('field-text').editorialEditor.value('Fine.\\n<IF:" + A + ">unclosed')");
        page.click("#editorial-preview-button");
        await(page, LIVE + " === 'The draft cannot be previewed.'");
        await(page, "document.getElementById('field-text').getAttribute('aria-invalid') === 'true'");
        await(page, "document.getElementById('field-text').editorialEditor.codemirror.getInputField()"
                + ".getAttribute('aria-invalid') === 'true'");

        // A failed save: "Error: " in the title, the focus on the summary, aria-invalid at the field.
        run(page, "document.getElementById('field-text').editorialEditor.value('Plain draft.')");
        // The preview moved to the Preview tab; the Edit tab shows the fields again.
        page.click("#editorial-tab-edit");
        page.fill("#field-name", "");
        page.click("#editorial-save");
        page.waitForFunction("() => document.readyState === 'complete' && document.getElementById('editorial-error-summary')");
        await(page, "document.activeElement.id === 'editorial-error-summary'");
        assertThat(js(page, "document.title.startsWith('Error: ')")).isEqualTo("true");
        assertThat(js(page, "document.getElementById('field-name').getAttribute('aria-invalid')")).isEqualTo("true");
        assertThat(savedName()).isEqualTo(saved);
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void theLinksOfTheErrorSummaryMoveTheFocusToTheControls(final UiDevice device) {
        Page page = open(EDITOR_A_B, device, "/admin/catalog/spells/" + SPELL);
        ready(page);
        page.fill("#field-name", "");
        run(page, "document.getElementById('field-text').editorialEditor.value('Broken.\\n<IF:" + A + ">unclosed')");
        page.click("#editorial-save");
        page.waitForFunction("() => document.readyState === 'complete' && document.getElementById('editorial-error-summary')");
        ready(page);
        await(page, "document.activeElement.id === 'editorial-error-summary'");

        // The preview hides the fields: the link opens the Edit tab again.
        page.click("#editorial-tab-preview");
        await(page, "document.getElementById('editorial-preview-pane').classList.contains('show')");
        page.click("#editorial-error-summary a[href='#field-name']");
        await(page, "document.activeElement.id === 'field-name'");
        assertThat(js(page, "document.activeElement.getAttribute('aria-invalid')")).isEqualTo("true");
        assertThat(js(page, "document.getElementById('field-name').getAttribute('aria-describedby')"))
                .contains("field-name-problem");
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void aSavedEntryShowsOneToastAndAnEntryOfTheHistory(final UiDevice device) {
        String toast = "document.querySelectorAll('#admin-toast-container [data-torg-toast-code=\\'editorial-entry-saved\\']')";
        Page page = open(EDITOR_A_B, device, "/admin/catalog/spells/" + SPELL);
        ready(page);
        page.fill("#field-name", "SYN " + device);
        page.click("#editorial-save");
        page.waitForLoadState();

        await(page, toast + ".length === 1");
        assertThat(js(page, toast + "[0].textContent")).contains("The entry is saved.");
        await(page, "document.querySelector('[data-notification-bell] [data-notification-entry]').textContent"
                + ".includes('The entry is saved.')");
        assertThat(savedName()).isEqualTo("SYN " + device);
        page.reload();
        ready(page);
        assertThat(js(page, toast + ".length")).isEqualTo("0");
    }

    private static void ready(final Page page) {
        page.waitForFunction("() => document.readyState === 'complete' && window.htmx"
                + " && document.getElementById('field-publications').tomselect"
                + " && document.getElementById('field-text').editorialEditor");
    }

    /** Evaluates a JavaScript expression in the page and returns its value as text. */
    private static String js(final Page page, final String expression) {
        return String.valueOf(page.evaluate("() => (" + expression + ")"));
    }

    /** Runs a JavaScript statement in the page for its effect; its result is dropped. */
    private static void run(final Page page, final String statement) {
        page.evaluate("() => { " + statement + "; }");
    }

    /** Waits until a JavaScript expression in the page is true. */
    private static void await(final Page page, final String condition) {
        page.waitForFunction("() => (" + condition + ")");
    }

    private String savedName() {
        return jdbc.queryForObject("SELECT name FROM torg_spell WHERE id = ?", String.class, SPELL);
    }
}
