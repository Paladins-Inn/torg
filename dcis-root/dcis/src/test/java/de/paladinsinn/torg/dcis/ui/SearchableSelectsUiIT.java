/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.ui;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.BoundingBox;
import com.microsoft.playwright.options.AriaRole;
import de.paladinsinn.torg.core.test.ui.LayoutRules;
import de.paladinsinn.torg.core.test.ui.UiSelects;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static de.paladinsinn.torg.core.test.ui.UiDevice.DESKTOP;
import static de.paladinsinn.torg.core.test.ui.UiDevice.PHONE;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The searchable select boxes of the DCIS in a real browser (ADR-034, ADR-058): a select box with more than 20 entries
 * becomes searchable, a shorter one stays native. The note select box of the report form has more than 20 entries,
 * because the UI data holds {@value DcisUiData#LASTING_NOTES} notes that are active on every day of the tests; its
 * success select box has five entries. This class adds {@value #FURTHER_OPERATIVES} operatives, so the operative picker
 * of the briefing has more than 20 entries. The rules that no page of the DCIS reaches today (a refused submission of a
 * required select, a select that leaves the page, a select with several choices) are checked on a probe form that the
 * test puts into a page and announces like an htmx swap.
 */
class SearchableSelectsUiIT extends DcisUiTestSupport {
    private static final String NEW_REPORT = "/reports/new";
    private static final String NOTE = "#f-note";
    private static final String SUCCESS = "#f-success";
    private static final String DATE = "#f-date";
    private static final String NOTE_TILE = "/reports/note-tile";
    /** The label of the note select box ({@code reports.form.note}). */
    private static final String NOTE_LABEL = "Note to operatives";
    private static final int FURTHER_OPERATIVES = 7;
    private static final String PROBE_OPTIONS = IntStream.rangeClosed(1, 25)
            .mapToObj(index -> "<option value=\"p%02d\">Probe %02d</option>".formatted(index, index))
            .collect(Collectors.joining());
    /** A required select with an empty choice in a form that the browser validates. */
    private static final String REQUIRED_PROBE = "<form id=\"probe-form\" action=\"#\"><label for=\"probe\">Probe"
            + "</label><select id=\"probe\" name=\"probe\" required><option value=\"\">Choose</option>"
            + PROBE_OPTIONS + "</select><button type=\"submit\" id=\"probe-submit\">Go</button></form>";
    private static final String MULTIPLE_PROBE = "<label for=\"probe-multi\">Probes</label><select id=\"probe-multi\""
            + " name=\"probes\" multiple>" + PROBE_OPTIONS + "</select>";
    /** Puts the HTML into the page and announces it like an htmx swap of the new element. */
    private static final String INJECT = "html => { const box = document.createElement('div'); box.id = 'probe-box';"
            + " box.innerHTML = html; document.querySelector('#dcis-main').prepend(box);"
            + " box.dispatchEvent(new CustomEvent('htmx:after:settle', { bubbles: true })); }";
    /** A long select that opts out of the enhancement. */
    private static final String OPT_OUT_PROBE = "<label for=\"probe-out\">Probe</label><select id=\"probe-out\""
            + " name=\"probe\" data-searchable=\"false\">" + PROBE_OPTIONS + "</select>";
    private static final String LIVE_CONTROLS = "() => window.TorgSearchableSelects.instances.size";

    /** A required text field before the required select, in a form that the browser validates. */
    private static final String TEXT_FIRST_PROBE = "<form id=\"probe-form\" action=\"#\"><label for=\"probe-text\">"
            + "Text</label><input id=\"probe-text\" name=\"text\" required><label for=\"probe\">Probe</label>"
            + "<select id=\"probe\" name=\"probe\" required><option value=\"\">Choose</option>" + PROBE_OPTIONS
            + "</select><button type=\"submit\" id=\"probe-submit\">Go</button></form>";
    private static final String PROBE_ERROR = "#probe-ts-error";
    private static final Pattern DESCRIBED_BY_ERROR = Pattern.compile("(^|\\s)probe-ts-error(\\s|$)");

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeAll
    static void insertFurtherOperatives(@Autowired final JdbcTemplate jdbc) {
        DcisUiData.insertFurtherOperatives(jdbc, FURTHER_OPERATIVES);
    }

    @Test
    void aLongSelectIsSearchableAndAShortOneStaysNative() {
        Page page = open(DcisPersonas.COMMANDER, DESKTOP, NEW_REPORT);

        UiSelects.assertSearchable(page.locator(NOTE));
        UiSelects.assertNative(page.locator(SUCCESS));
        // The select boxes of the sidebar are short too.
        UiSelects.assertNative(page.locator(FACTION_SELECT));
    }

    @Test
    void aLongSelectWithTheOptOutAttributeStaysNative() {
        Page page = open(DcisPersonas.COMMANDER, DESKTOP, NEW_REPORT);
        page.evaluate(INJECT, OPT_OUT_PROBE);

        UiSelects.assertNative(page.locator("#probe-out"));
        // Other long select boxes of the page are still enhanced.
        UiSelects.assertSearchable(page.locator(NOTE));
    }

    @Test
    void theHourOfABriefingIsNotSearchable() {
        Page page = open(DcisPersonas.COMMANDER, DESKTOP, "/briefings/new");

        UiSelects.assertNative(page.locator("#f-hour"));
        UiSelects.assertNative(page.locator("#f-minute"));
    }

    @Test
    void aSearchedNoteArrivesWithTheReport() {
        Page page = open(DcisPersonas.COMMANDER, DESKTOP, NEW_REPORT);
        page.locator("#f-name").fill("SYN-UI-Searched Report");
        // A day on which the note is active; the date reloads the options, which ends with a request of the tile.
        page.waitForRequest(request -> request.url().contains(NOTE_TILE),
                () -> page.locator(DATE).fill("2026-12-01"));
        Locator note = page.locator(NOTE);

        // A part of the name finds the one note.
        Locator offered = UiSelects.search(note, "N07");
        assertThat(offered).hasCount(1);
        page.waitForRequest(request -> request.url().contains(NOTE_TILE), () -> offered.first().click());

        assertThat(UiSelects.chosenValues(note)).containsExactly(DcisUiData.note(7).toString());
        LayoutRules.assertVisible(page.locator("#dcis-related-tile").getByText(DcisUiData.noteName(7)));
        page.locator("#dcis-main form button[type=submit]").click();
        page.waitForURL(url -> !url.endsWith(NEW_REPORT));
        LayoutRules.assertVisible(page.locator(".dcis-note-aside").getByText(DcisUiData.noteName(7)));
    }

    @Test
    void theKeyboardOperatesTheSearchableSelect() {
        Page page = open(DcisPersonas.COMMANDER, DESKTOP, NEW_REPORT);
        page.locator(SUCCESS).focus();

        // Tab moves from the success select box to the search field of the note select box.
        page.keyboard().press("Tab");
        Locator combobox = page.getByRole(AriaRole.COMBOBOX, new Page.GetByRoleOptions().setName(NOTE_LABEL));
        assertThat(combobox).isFocused();
        // The name is the label and the chosen entry, so a screen reader reads the value too.
        assertThat(combobox).hasAccessibleName(NOTE_LABEL + " None");

        page.keyboard().type("N03");
        assertThat(page.locator("#f-note-ts-status")).hasText("Matching entries: 1");
        page.keyboard().press("Enter");
        assertThat(combobox).hasAttribute("aria-expanded", "false");
        assertThat(UiSelects.chosenValues(page.locator(NOTE))).containsExactly(DcisUiData.note(3).toString());
        assertThat(combobox).hasAccessibleName(NOTE_LABEL + " " + DcisUiData.noteName(3));
        assertThat(page.locator("#f-note-ts-status")).hasText("");

        page.keyboard().type("no such rumour");
        assertThat(page.locator("#f-note-ts-status")).hasText("Matching entries: 0");
        assertThat(page.locator("#f-note-ts-dropdown .no-results")).hasText("No matching entry");
        page.keyboard().press("Escape");
        assertThat(combobox).hasAttribute("aria-expanded", "false");
    }

    @Test
    void theSearchableSelectKeepsItsLabelDescriptionAndControlledTile() {
        Page page = open(DcisPersonas.COMMANDER, DESKTOP, NEW_REPORT);

        Locator combobox = page.getByRole(AriaRole.COMBOBOX, new Page.GetByRoleOptions().setName(NOTE_LABEL));
        LayoutRules.assertVisible(combobox);
        assertThat(combobox).hasAttribute("aria-describedby", Pattern.compile("(^|\\s)f-note-ts-hint(\\s|$)"));
        assertThat(combobox).hasAttribute("aria-describedby", Pattern.compile("(^|\\s)f-note-help(\\s|$)"));
        assertThat(combobox).hasAttribute("aria-controls", Pattern.compile("(^|\\s)dcis-related-tile(\\s|$)"));
        assertThat(page.locator("#f-note-ts-hint")).hasText("Type to filter the list.");
        assertThat(page.locator("#f-note-ts-status")).hasAttribute("aria-live", "polite");
        // The search field is not required: the note is optional.
        assertThat(combobox).not().hasAttribute("aria-required", "true");
    }

    @Test
    void theSearchableSelectFitsOnAPhone() {
        Page page = open(DcisPersonas.COMMANDER, PHONE, NEW_REPORT);

        UiSelects.assertSearchable(page.locator(NOTE));
        LayoutRules.assertInsideViewport(page.locator(NOTE + " + .ts-wrapper"));
        LayoutRules.assertNoHorizontalOverflow(page);
    }

    @Test
    void aNewDateBringsItsNotesIntoTheSearchableSelect() {
        Page page = open(DcisPersonas.COMMANDER, DESKTOP, NEW_REPORT);
        Locator note = page.locator(NOTE);
        // The known entry first: the search finds a lasting note, but not the dated one on the day of the test run.
        assertThat(UiSelects.search(note, "N01")).hasCount(1);
        assertThat(UiSelects.search(note, "Dated")).hasCount(0);
        page.keyboard().press("Escape");

        // The date reloads the options of the select; htmx swaps them into the original select box.
        page.waitForRequest(request -> request.url().contains(NOTE_TILE),
                () -> page.locator(DATE).fill(DcisUiData.DATED_NOTE_DAY));

        UiSelects.assertSearchable(note);
        UiSelects.choose(note, DcisUiData.DATED_NOTE_NAME);
        assertThat(UiSelects.chosenValues(note)).containsExactly(DcisUiData.DATED_NOTE.toString());
        LayoutRules.assertVisible(page.locator("#dcis-related-tile").getByText(DcisUiData.DATED_NOTE_NAME));
    }

    @Test
    void theOperativePickerOfTheBriefingIsSearchable() {
        Page page = open(DcisPersonas.COMMANDER, DESKTOP, "/briefings/" + DcisUiData.BRIEFING);
        page.locator("#dcis-tab-team").click();
        Locator picker = page.locator("#add-operative");
        UiSelects.assertSearchable(picker);
        LayoutRules.assertInsideViewport(page.locator("#add-operative + .ts-wrapper"));

        // The picker is required and has no empty choice: an operative is always chosen.
        assertThat(UiSelects.chosenValues(picker)).hasSize(1).doesNotContain("");
        String name = DcisUiData.furtherOperativeName(FURTHER_OPERATIVES);
        UiSelects.choose(picker, name);
        assertKeepsItsSizeWithoutFocus(page);
        try {
            page.waitForResponse(response -> response.url().endsWith("/add")
                            && "POST".equals(response.request().method()),
                    () -> picker.locator("xpath=ancestor::form//button[@type='submit']").click());

            page.navigate(url("/briefings/" + DcisUiData.BRIEFING));
            page.locator("#dcis-tab-team").click();
            LayoutRules.assertVisible(page.locator("#dcis-pane-team").getByText(name)
                    .filter(new Locator.FilterOptions().setVisible(true)).first());
        } finally {
            // The other tests of the class expect the team of the UI data.
            UUID added = DcisUiData.furtherOperative(FURTHER_OPERATIVES);
            jdbc.update("DELETE FROM history_entry WHERE owner_id = ?", added);
            jdbc.update("DELETE FROM dcis_briefing_participant WHERE briefing_id = ? AND operative_id = ?",
                    DcisUiData.BRIEFING, added);
        }
    }

    @Test
    void theOperativePickerFitsOnAPhone() {
        Page page = open(DcisPersonas.COMMANDER, PHONE, "/briefings/" + DcisUiData.BRIEFING);
        page.locator("#dcis-tab-team").click();
        Locator picker = page.locator("#add-operative");
        UiSelects.assertSearchable(picker);

        UiSelects.search(picker, "SYN-UI");
        LayoutRules.assertInsideViewport(page.locator("#add-operative + .ts-wrapper"));
        LayoutRules.assertInsideViewport(page.locator("#add-operative-ts-dropdown"));
        LayoutRules.assertNoHorizontalOverflow(page);
        // A long name stays on one line of the control.
        UiSelects.choose(picker, DcisUiData.longName(1));
        assertKeepsItsSizeWithoutFocus(page);
        LayoutRules.assertNoHorizontalOverflow(page);
    }

    /**
     * Asserts that the control of the operative picker keeps its size when it loses the focus, so the button beside or
     * below it stays under the pointer.
     */
    private static void assertKeepsItsSizeWithoutFocus(final Page page) {
        Locator control = page.locator("#add-operative + .ts-wrapper");
        assertThat(page.locator("#add-operative-ts-control")).isFocused();
        BoundingBox focused = control.boundingBox();
        page.locator("#briefing-add").click();
        assertThat(page.locator("#add-operative-ts-control")).not().isFocused();
        BoundingBox blurred = control.boundingBox();
        assertThat(blurred.width).isEqualTo(focused.width);
        assertThat(blurred.height).isEqualTo(focused.height);
    }

    @Test
    void aRefusedSubmissionMarksTheControlAndMovesTheFocusToIt() {
        Page page = open(DcisPersonas.COMMANDER, DESKTOP, NEW_REPORT);
        page.evaluate(INJECT, REQUIRED_PROBE);
        Locator probe = page.locator("#probe");
        UiSelects.assertSearchable(probe);
        Locator combobox = page.locator("#probe-ts-control");
        assertThat(combobox).hasAttribute("aria-required", "true");
        assertThat(combobox).not().hasAttribute("aria-invalid", "true");

        page.locator("#probe-submit").click();

        assertThat(combobox).isFocused();
        assertThat(combobox).hasAttribute("aria-invalid", "true");
        // The message of the browser is visible below the control and describes the search field.
        LayoutRules.assertVisible(page.locator(PROBE_ERROR));
        assertThat(page.locator(PROBE_ERROR)).not().hasText("");
        assertThat(combobox).hasAttribute("aria-describedby", DESCRIBED_BY_ERROR);
        UiSelects.choose(probe, "Probe 03");
        assertThat(combobox).not().hasAttribute("aria-invalid", "true");
        assertThat(page.locator(PROBE_ERROR)).isHidden();
        assertThat(combobox).not().hasAttribute("aria-describedby", DESCRIBED_BY_ERROR);
    }

    @Test
    void anEarlierRefusedFieldKeepsTheFocus() {
        Page page = open(DcisPersonas.COMMANDER, DESKTOP, NEW_REPORT);
        page.evaluate(INJECT, TEXT_FIRST_PROBE);
        UiSelects.assertSearchable(page.locator("#probe"));

        page.locator("#probe-submit").click();

        // The browser focuses the first refused field; the select is marked but does not take the focus.
        assertThat(page.locator("#probe-text")).isFocused();
        assertThat(page.locator("#probe-ts-control")).hasAttribute("aria-invalid", "true");
        LayoutRules.assertVisible(page.locator(PROBE_ERROR));
    }

    @Test
    void aChangeOfTheSelectItselfIsShownByTheControl() {
        Page page = open(DcisPersonas.COMMANDER, DESKTOP, NEW_REPORT);
        page.evaluate(INJECT, REQUIRED_PROBE);
        UiSelects.assertSearchable(page.locator("#probe"));
        page.locator("#probe-submit").click();
        LayoutRules.assertVisible(page.locator(PROBE_ERROR));

        page.locator("#probe").evaluate("e => { e.value = 'p07'; e.dispatchEvent(new Event('change', { bubbles: true }));"
                + " }");

        assertThat(page.locator("#probe + .ts-wrapper .ts-control .item")).hasText("Probe 07");
        assertThat(page.locator("#probe-ts-control")).hasAccessibleName("Probe Probe 07");
        // The change clears the mark and the message.
        assertThat(page.locator("#probe-ts-control")).not().hasAttribute("aria-invalid", "true");
        assertThat(page.locator(PROBE_ERROR)).isHidden();
        assertThat(page.locator("#probe-ts-status")).hasText("");
    }

    @Test
    void theRemoveButtonsOfAMultipleSelectHaveANameEach() {
        Page page = open(DcisPersonas.COMMANDER, DESKTOP, NEW_REPORT);
        page.evaluate(INJECT, MULTIPLE_PROBE);
        Locator probe = page.locator("#probe-multi");

        UiSelects.choose(probe, "Probe 02");
        UiSelects.choose(probe, "Probe 11");

        Locator remove = page.locator("#probe-multi + .ts-wrapper .item .remove");
        assertThat(remove).hasCount(2);
        assertThat(remove.first()).hasAttribute("aria-label", "Remove Probe 02");
        assertThat(remove.last()).hasAttribute("aria-label", "Remove Probe 11");
        // The name holds the chosen entries, not the names of the remove buttons.
        assertThat(page.locator("#probe-multi-ts-control")).hasAccessibleName("Probes Probe 02, Probe 11");
    }

    @Test
    void aControlWhoseSelectLeftThePageIsDestroyed() {
        Page page = open(DcisPersonas.COMMANDER, DESKTOP, NEW_REPORT);
        page.evaluate(INJECT, REQUIRED_PROBE);
        UiSelects.assertSearchable(page.locator("#probe"));
        int live = ((Number) page.evaluate(LIVE_CONTROLS)).intValue();

        // A swap replaces the probe; the next swap finds its control detached.
        page.evaluate("() => { const box = document.getElementById('probe-box'); box.innerHTML = '<p>Swapped</p>';"
                + " box.dispatchEvent(new CustomEvent('htmx:after:settle', { bubbles: true })); }");

        assertThat(((Number) page.evaluate(LIVE_CONTROLS)).intValue()).isEqualTo(live - 1);
    }

    @Test
    void theScriptRegistersItselfOnlyOnce() {
        Page page = open(DcisPersonas.COMMANDER, DESKTOP, NEW_REPORT);
        page.evaluate("() => { window.TorgSearchableSelects.marker = 'first'; }");
        int live = ((Number) page.evaluate(LIVE_CONTROLS)).intValue();

        // htmx runs the scripts of a restored page again.
        page.addScriptTag(new Page.AddScriptTagOptions().setUrl(url("/torg/js/searchable-selects.js")));
        page.evaluate(INJECT, REQUIRED_PROBE);

        assertThat(page.evaluate("() => window.TorgSearchableSelects.marker")).isEqualTo("first");
        assertThat(((Number) page.evaluate(LIVE_CONTROLS)).intValue()).isEqualTo(live + 1);
    }
}
