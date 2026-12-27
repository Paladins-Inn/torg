/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.ui;

import com.microsoft.playwright.Page;
import de.paladinsinn.torg.core.test.ui.Persona;
import de.paladinsinn.torg.core.test.ui.UiDevice;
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
 * A11Y-30 and A11Y-31 with real key presses of Playwright (ADR-058): Tab and Shift+Tab indent lists inside the Markdown
 * editor, Escape arms a way out for the next Tab or Shift+Tab, and any other key disarms it. The toolbar has a name and
 * a roving tabindex, the condition buttons and the Codex link button work with Enter and Space, the link picker takes
 * the focus and gives it back on Escape. The CodeMirror input carries the label and the descriptions, and the visible
 * editor shows the focus ring while it has the focus. An editor of two publications signs in through the real OIDC
 * sign-in; the saved text stays unchanged.
 */
@Sql(scripts = {"/sql/editorial-suite-keyboard-ui.sql", "/sql/editorial-fixture-keys.sql",
        "/sql/editorial-catalog-seed.sql"}, executionPhase = BEFORE_TEST_CLASS)
@Sql(scripts = {"/sql/editorial-suite-keyboard-ui.sql", "/sql/editorial-fixture-keys.sql",
        "/sql/editorial-tags-cleanup.sql", "/sql/editorial-created-cleanup.sql",
        "/sql/editorial-catalog-cleanup.sql"}, executionPhase = AFTER_TEST_CLASS)
class EditorialEditorKeyboardUiIT extends CodexUiTestSupport {
    private static final String SUITE = "keyboard-ui";
    private static final String A = SUITE + "-a";
    private static final String B = SUITE + "-b";
    /** The fixture spell of publication A whose text depends on publication B. */
    private static final UUID SPELL = fixtureId(SUITE, 7);
    private static final Persona EDITOR_A_B = CodexPersonas.editor(SUITE + "-editor", A, B);

    private static final String EDITOR = "document.getElementById('field-text').editorialEditor";
    private static final String INPUT = EDITOR + ".codemirror.getInputField()";
    private static final String IN_EDITOR = "document.activeElement === " + INPUT;
    private static final String WRAPPER = "document.querySelector('.EasyMDEContainer .CodeMirror')";
    private static final String LABEL = "document.getElementById('field-text-label').textContent.trim()";
    private static final String TOOLBAR = "document.querySelector('.editor-toolbar')";
    private static final String PICKER = "document.getElementById('field-text-link-picker')";
    private static final String LINK = "document.querySelector('.editor-toolbar button.codex-link')";

    private static final String TAB = "Tab";
    private static final String SHIFT_TAB = "Shift+Tab";
    private static final String ESCAPE = "Escape";
    private static final String ENTER = "Enter";
    private static final String SPACE = "Space";
    private static final String ARROW_LEFT = "ArrowLeft";
    private static final String ARROW_RIGHT = "ArrowRight";
    private static final String HOME = "Home";
    private static final String END = "End";

    @Autowired
    private JdbcTemplate jdbc;

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void theKeyboardLeavesTheEditorAndOperatesItsTools(final UiDevice device) {
        String saved = savedText();
        Page page = open(EDITOR_A_B, device, "/admin/catalog/spells/" + SPELL);
        page.waitForFunction("() => document.readyState === 'complete'"
                + " && document.querySelector('.EasyMDEContainer') && " + EDITOR);

        // A11Y-31: the input that CodeMirror types into has the name and the descriptions of the field.
        assertThat(js(page, INPUT + ".getAttribute('aria-labelledby')")).isEqualTo("field-text-label");
        assertThat(js(page, "document.querySelector('label[for=\"field-text\"]').id")).isEqualTo("field-text-label");
        assertThat(js(page, LABEL)).isNotBlank();
        assertThat(js(page, INPUT + ".getAttribute('aria-describedby')")).isEqualTo("field-text-help field-text-keys");
        assertThat(js(page, "(() => { const k = document.getElementById('field-text-keys');"
                + " return !k.hidden && k.offsetParent !== null ? k.textContent.trim() : 'hidden'; })()"))
                .isEqualTo("Press Escape, then Tab or Shift+Tab, to leave the editor.");
        run(page, "document.getElementById('field-text').setAttribute('aria-describedby',"
                + " 'field-text-problem field-text-help')");
        await(page, INPUT + ".getAttribute('aria-describedby') === 'field-text-problem field-text-help field-text-keys'");
        run(page, "document.getElementById('field-text').setAttribute('aria-describedby', 'field-text-help')");
        await(page, INPUT + ".getAttribute('aria-describedby') === 'field-text-help field-text-keys'");

        // Tab and Shift+Tab still indent and unindent a list item.
        run(page, "(() => { const cm = " + EDITOR + ".codemirror; cm.setValue('* Item'); cm.focus();"
                + " cm.setCursor({line: 0, ch: 6}); return 'ok'; })()");
        assertThat(js(page, IN_EDITOR)).isEqualTo("true");
        assertThat(focusRing(page, WRAPPER)).isEqualTo("on");
        press(page, TAB);
        assertThat(value(page)).isEqualTo("\t* Item");
        assertThat(js(page, IN_EDITOR)).isEqualTo("true");
        press(page, SHIFT_TAB);
        assertThat(value(page)).isEqualTo("* Item");
        assertThat(js(page, IN_EDITOR)).isEqualTo("true");

        // Another key after Escape disarms the way out.
        press(page, ESCAPE);
        press(page, ARROW_LEFT);
        press(page, TAB);
        assertThat(value(page)).isEqualTo("\t* Item");
        assertThat(js(page, IN_EDITOR)).isEqualTo("true");
        // In full-screen mode, Escape only leaves the full screen.
        run(page, EDITOR + ".value('* Item')");
        run(page, "(() => { window.EasyMDE.toggleFullScreen(" + EDITOR + "); const cm = " + EDITOR + ".codemirror;"
                + " cm.focus(); cm.setCursor({line: 0, ch: 6}); return 'ok'; })()");
        assertThat(js(page, EDITOR + ".codemirror.getOption('fullScreen')")).isEqualTo("true");
        press(page, ESCAPE);
        assertThat(js(page, EDITOR + ".codemirror.getOption('fullScreen')")).isEqualTo("false");
        press(page, TAB);
        assertThat(value(page)).isEqualTo("\t* Item");
        assertThat(js(page, IN_EDITOR)).isEqualTo("true");
        run(page, EDITOR + ".value('* Item')");
        run(page, EDITOR + ".codemirror.setCursor({line: 0, ch: 6})");

        // Escape, then Tab: the focus leaves the editor to the next control, the text stays.
        press(page, ESCAPE);
        press(page, TAB);
        assertThat(js(page, "document.activeElement.matches('[data-marker-publication]')")).isEqualTo("true");
        assertThat(value(page)).isEqualTo("* Item");
        assertThat(focusRing(page, WRAPPER)).isEqualTo("off");

        // Escape, then Shift+Tab: the focus goes back to the toolbar, which has a name and one tab stop.
        run(page, EDITOR + ".codemirror.focus()");
        run(page, EDITOR + ".codemirror.execCommand('selectAll')");
        press(page, ESCAPE);
        press(page, SHIFT_TAB);
        assertThat(js(page, "document.activeElement.matches('.editor-toolbar button.heading')")).isEqualTo("true");
        assertThat(js(page, TOOLBAR + ".getAttribute('role') + '|' + " + TOOLBAR + ".getAttribute('aria-label')"))
                .isEqualTo("toolbar|Formatting tools: " + js(page, LABEL));
        assertThat(focusRing(page, "document.activeElement")).isEqualTo("on");
        assertThat(tabStops(page)).isEqualTo("heading");
        press(page, ARROW_RIGHT);
        assertThat(tabStops(page)).isEqualTo("bold");
        assertThat(js(page, "document.activeElement.matches('button.bold')")).isEqualTo("true");
        press(page, END);
        assertThat(tabStops(page)).isEqualTo("codex-link");
        press(page, HOME);
        assertThat(tabStops(page)).isEqualTo("heading");
        press(page, ARROW_LEFT);
        assertThat(tabStops(page)).isEqualTo("codex-link");
        press(page, ARROW_RIGHT);
        assertThat(tabStops(page)).isEqualTo("heading");
        assertThat(js(page, "document.activeElement.matches('button.heading')")).isEqualTo("true");

        // The condition buttons work with Enter and Space.
        press(page, END);
        press(page, ARROW_LEFT);
        press(page, ARROW_LEFT);
        assertThat(js(page, "document.activeElement.matches('button.owner-condition')")).isEqualTo("true");
        press(page, ENTER);
        assertThat(value(page)).isEqualTo("<IF:" + A + ">* Item</IF>");
        assertThat(js(page, IN_EDITOR)).isEqualTo("true");
        run(page, EDITOR + ".codemirror.execCommand('selectAll')");
        press(page, ESCAPE);
        press(page, SHIFT_TAB);
        assertThat(tabStops(page)).isEqualTo("owner-condition");
        press(page, ARROW_RIGHT);
        press(page, SPACE);
        assertThat(value(page)).isEqualTo("<IF:!" + A + "><IF:" + A + ">* Item</IF></IF>");

        // The Codex link button opens the link picker with the focus inside; Escape closes it and returns the focus.
        assertThat(js(page, LINK + ".getAttribute('aria-controls') + '|' + " + LINK + ".getAttribute('aria-expanded')"))
                .isEqualTo("field-text-link-picker|false");
        press(page, ESCAPE);
        press(page, SHIFT_TAB);
        press(page, END);
        press(page, ENTER);
        assertThat(js(page, "!" + PICKER + ".hidden && document.activeElement.matches('[data-link-search]')"
                + " && " + LINK + ".getAttribute('aria-expanded')")).isEqualTo("true");
        press(page, ESCAPE);
        assertThat(js(page, PICKER + ".hidden && document.activeElement === " + LINK + " && "
                + LINK + ".getAttribute('aria-expanded') === 'false'")).isEqualTo("true");
        assertThat(tabStops(page)).isEqualTo("codex-link");
        press(page, SPACE);
        assertThat(js(page, "!" + PICKER + ".hidden && document.activeElement.matches('[data-link-search]')"))
                .isEqualTo("true");
        press(page, SHIFT_TAB);
        assertThat(js(page, "document.activeElement.matches('[data-link-area]')")).isEqualTo("true");
        press(page, ESCAPE);
        assertThat(js(page, PICKER + ".hidden && document.activeElement === " + LINK)).isEqualTo("true");
        assertThat(savedText()).isEqualTo(saved);
    }

    /** Presses and releases a key like a user, so the browser runs its default actions (focus moves, clicks). */
    private static void press(final Page page, final String key) {
        page.keyboard().press(key);
    }

    /** Evaluates a JavaScript expression in the page and returns its value as text. */
    private static String js(final Page page, final String expression) {
        return String.valueOf(page.evaluate("() => (" + expression + ")"));
    }

    /** Runs a JavaScript statement in the page for its effect; its result, which may be a cyclic object, is dropped. */
    private static void run(final Page page, final String statement) {
        page.evaluate("() => { " + statement + "; }");
    }

    /** Waits until a JavaScript expression in the page is true. */
    private static void await(final Page page, final String condition) {
        page.waitForFunction("() => (" + condition + ")");
    }

    /** The Markdown source in the editor. */
    private static String value(final Page page) {
        return js(page, EDITOR + ".value()");
    }

    /** The names of the toolbar buttons that the Tab key reaches; a roving tabindex leaves exactly one. */
    private static String tabStops(final Page page) {
        return js(page, "[...document.querySelectorAll('.editor-toolbar button')].filter(b => b.tabIndex === 0)"
                + ".map(b => [...b.classList].find(c => !c.startsWith('bi') && c !== 'active')).join(',')");
    }

    /** "on" when the element shows the focus ring of A11Y-08: a white 3px outline with a dark halo. */
    private static String focusRing(final Page page, final String element) {
        return js(page, "(() => { const s = getComputedStyle(" + element + ");"
                + " return s.outlineStyle === 'solid' && s.outlineWidth === '3px'"
                + " && s.outlineColor === 'rgb(255, 255, 255)' && s.boxShadow.includes('5px') ? 'on' : 'off'; })()");
    }

    private String savedText() {
        return jdbc.queryForObject("SELECT text FROM torg_spell WHERE id = ?", String.class, SPELL);
    }
}
