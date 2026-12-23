/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.test.ui;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.assertions.LocatorAssertions;
import com.microsoft.playwright.options.SelectOption;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/**
 * Operates a select box in a UI test, whether it is a native {@code <select>} or a searchable control of Tom Select
 * (ADR-034, ADR-058).
 *
 * <p>Tom Select keeps the original {@code <select>}, hides it, and places its control right after it. The methods take
 * the locator of the original select, so a test reads the same whether a list is short and stays native or is long and
 * becomes searchable. The chosen options are read from the original select, which the form submits.</p>
 */
public final class UiSelects {
    /** The class that Tom Select gives the original select it enhances. */
    private static final Pattern ENHANCED = Pattern.compile("(^|\\s)tomselected(\\s|$)");
    /**
     * The ids of the select, of the option list, and of the search field of an enhanced select; {@code null} for a
     * native select. Tom Select gives the select an id if it has none.
     */
    private static final String CONTROL_IDS = "e => e.tomselect ? [e.tomselect.inputId,"
            + " e.tomselect.dropdown_content.id, e.tomselect.control_input.id] : null";

    /**
     * {@code true} once the enhanced select with the id has filtered its options for the text and has no delayed
     * filtering pending ({@code refreshTimeout}).
     */
    private static final String SEARCHED = "([id, text]) => { const t = document.getElementById(id).tomselect;"
            + " return !t.refreshTimeout && t.lastQuery === text; }";
    /** How long {@link #choose} waits for Tom Select to enhance a select, for example after an htmx swap. */
    private static final double ENHANCEMENT_WAIT_MILLIS = 300;

    private UiSelects() {
    }

    /**
     * @param select the original select
     * @return {@code true} if Tom Select enhances the select, at the moment of the call
     */
    public static boolean isSearchable(Locator select) {
        return controlIds(select) != null;
    }

    /**
     * Asserts that Tom Select enhances the select, waiting for it like Playwright does.
     *
     * @param select the original select
     */
    public static void assertSearchable(Locator select) {
        assertThat(select).hasClass(ENHANCED);
    }

    /**
     * Asserts that the select is a native select that Tom Select does not enhance, waiting like Playwright does.
     *
     * @param select the original select
     */
    public static void assertNative(Locator select) {
        assertThat(select).not().hasClass(ENHANCED);
    }

    /**
     * Types the text into the search field of a searchable select, as a user does.
     *
     * @param select the original select, enhanced by Tom Select
     * @param text   the search text, for example a part of the label of an option
     * @return the options that the open list offers for the text
     * @throws AssertionError if the select is not searchable
     */
    public static Locator search(Locator select, String text) {
        List<?> ids = controlIds(select);
        if (ids == null) {
            throw new AssertionError("The select " + select + " is not searchable.");
        }
        // The control opens the list on a click; the search field of a single select is moved out of sight while the
        // control is not focused, so the click goes to the control, and the text to the focused field.
        if (!(Boolean) select.evaluate("e => e.tomselect.isFocused")) {
            // A click on a focused control with an open list would close it again.
            select.page().locator("[id='" + ids.get(0) + "'] + .ts-wrapper > .ts-control").click();
        }
        select.page().locator("[id='" + ids.get(2) + "']").fill(text);
        // Tom Select filters the list a moment after the input; a click before that would be undone when the list
        // opens again with the filtered options.
        // Tom Select searches for the trimmed text.
        select.page().waitForFunction(SEARCHED, List.of(ids.get(0), text.strip()));
        return select.page().locator("[id='" + ids.get(1) + "'] [data-selectable]");
    }

    /**
     * Chooses the option with the label. A searchable select gets the label typed into its search field, and the
     * offered option with exactly that label is clicked. A native select gets the option chosen directly. In a select
     * that allows several options, the option is added to the chosen ones. A select that htmx has just swapped in may
     * not be enhanced yet, so the method waits a short time for Tom Select before it treats the select as native.
     *
     * @param select the original select
     * @param label  the visible label of the option
     */
    public static void choose(Locator select, String label) {
        if (becomesSearchable(select)) {
            search(select, label)
                    .filter(new Locator.FilterOptions().setHasText(exactly(label)))
                    .first()
                    .click();
            return;
        }
        List<String> labels = new ArrayList<>();
        if ((Boolean) select.evaluate("e => e.multiple")) {
            labels.addAll(chosenLabels(select));
        }
        labels.add(label);
        select.selectOption(labels.stream().map(chosen -> new SelectOption().setLabel(chosen))
                .toArray(SelectOption[]::new));
    }

    /**
     * @param select the original select
     * @return the labels of the chosen options, in the order of the options
     */
    public static List<String> chosenLabels(Locator select) {
        return strings(select.evaluate("e => Array.from(e.selectedOptions, o => o.textContent.trim())"));
    }

    /**
     * @param select the original select
     * @return the values of the chosen options, in the order of the options; the form submits these
     */
    public static List<String> chosenValues(Locator select) {
        return strings(select.evaluate("e => Array.from(e.selectedOptions, o => o.value)"));
    }

    /**
     * @param label a label
     * @return a pattern that matches exactly the label; Playwright runs it as a JavaScript regular expression, which
     *         knows no {@code \Q...\E}, so each special character is escaped on its own
     */
    static Pattern exactly(String label) {
        return Pattern.compile("^" + label.replaceAll("[\\\\^$.|?*+()\\[\\]{}/-]", "\\\\$0") + "$");
    }

    private static boolean becomesSearchable(Locator select) {
        try {
            assertThat(select).hasClass(ENHANCED, new LocatorAssertions.HasClassOptions()
                    .setTimeout(ENHANCEMENT_WAIT_MILLIS));
            return true;
        } catch (AssertionError stillNative) {
            return false;
        }
    }

    private static List<?> controlIds(Locator select) {
        return (List<?>) select.evaluate(CONTROL_IDS);
    }

    private static List<String> strings(Object values) {
        return ((List<?>) values).stream().map(String::valueOf).toList();
    }
}
