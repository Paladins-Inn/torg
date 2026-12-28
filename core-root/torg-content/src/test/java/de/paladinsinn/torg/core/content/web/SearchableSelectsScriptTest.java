/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.web;

import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Route;
import de.paladinsinn.torg.core.content.text.SearchableSelectTexts;
import de.paladinsinn.torg.core.test.i18n.ResourceBundleCompleteness;
import de.paladinsinn.torg.core.test.ui.UiBrowser;
import de.paladinsinn.torg.core.test.ui.UiDevice;
import de.paladinsinn.torg.core.test.ui.UiTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The shared accessible searchable select boxes {@code /torg/js/searchable-selects.js} (ADR-034, A11Y-11, A11Y-32) on
 * fixture pages: the automatic mode with its threshold, the swaps of htmx, and refused submissions, and the manual mode
 * of an application with its own texts, settings, and announce hook. The bundle has the texts in all four languages.
 */
class SearchableSelectsScriptTest {
    private static final String BUNDLE = SearchableSelectTexts.BUNDLE;
    private static final String BASE = "http://torg.test/";
    private static final String SCRIPT = "META-INF/resources/torg/js/searchable-selects.js";
    private static final String TOM_SELECT = "META-INF/resources/webjars/tom-select/*/dist/js/tom-select.complete.min.js";

    @Test
    void theBundleIsCompleteInAllFourLanguages() {
        assertThat(ResourceBundleCompleteness.problems(BUNDLE,
                List.of(Locale.GERMAN, Locale.forLanguageTag("es"), Locale.FRENCH), List.of())).isEmpty();
    }

    @Test
    void theTextsComeInTheLanguageOfTheLayoutWithTheirPlaceholders() {
        assertThat(SearchableSelectTexts.forLocale(Locale.FRENCH).apply("searchable-selects.results"))
                .isEqualTo("Entrées correspondantes : {0}");
        assertThat(SearchableSelectTexts.forLocale(null).apply("searchable-selects.hint"))
                .isEqualTo("Type to filter the list.");
        assertThat(SearchableSelectTexts.forLocale(Locale.JAPANESE).apply("searchable-selects.syn"))
                .isEqualTo("searchable-selects.syn");
    }

    @Nested
    @UiTest
    class InTheBrowser {
        private BrowserContext context;

        @AfterEach
        void close() {
            if (context != null) {
                context.close();
            }
        }

        @Test
        void theAutomaticModeEnhancesLongSelectsWithTheAccessibleAdditions() {
            Page page = open("""
                    <form id="form">
                      <label for="long">Long</label>
                      <select id="long" name="long" multiple required aria-describedby="long-help"
                              aria-controls="other">%s</select>
                      <div id="long-help">Help</div>
                      <label for="short">Short</label>
                      <select id="short" name="short"><option value="a">A</option></select>
                      <select id="off" data-searchable="false" aria-label="Off">%s</select>
                      <select id="named" aria-label="Named">%s</select>
                      <button id="submit" type="submit">Send</button>
                    </form>
                    <select id="loose" required class="is-invalid" aria-label="Loose">%s</select>
                    """.formatted(options(25), options(25), options(25), "<option value=\"\"></option>" + options(25)),
                    "");

            assertThat(js(page, "!!document.getElementById('long').tomselect && !document.getElementById('short')"
                    + ".tomselect && !document.getElementById('off').tomselect")).isEqualTo("true");
            String input = "document.getElementById('long').tomselect.control_input";
            assertThat(js(page, input + ".getAttribute('aria-describedby')")).isEqualTo("long-ts-hint long-help");
            assertThat(js(page, input + ".getAttribute('aria-required')")).isEqualTo("true");
            assertThat(js(page, input + ".getAttribute('aria-controls')")).endsWith("other");
            assertThat(js(page, input + ".getAttribute('data-ts-hint')")).isEqualTo("long-ts-hint");
            assertThat(js(page, "document.getElementById('long-ts-hint').textContent"))
                    .isEqualTo("Type to filter the list.");
            // A select named by aria-label is named by its own search field.
            assertThat(js(page, "document.getElementById('named').tomselect.control_input"
                    + ".getAttribute('aria-labelledby')")).isEqualTo("named-ts-control named-ts-value");

            // A choice names the entry in the search field and on its remove button.
            run(page, "document.getElementById('long').tomselect.addItem('o3')");
            assertThat(js(page, "document.getElementById('long-ts-value').textContent")).isEqualTo("Option 3");
            assertThat(js(page, "document.querySelector('#long + .ts-wrapper .remove').getAttribute('aria-label')"))
                    .isEqualTo("Remove Option 3");
            run(page, "document.getElementById('long').tomselect.addItem('o4')");
            run(page, "document.getElementById('long').tomselect.removeItem('o4')");
            assertThat(js(page, "document.getElementById('long-ts-value').textContent")).isEqualTo("Option 3");

            // Typing announces the number of matches in the polite status; an empty search empties it.
            run(page, "document.getElementById('long').tomselect.focus()");
            page.keyboard().type("Option 2");
            page.waitForFunction("() => document.getElementById('long-ts-status').textContent"
                    + " === 'Matching entries: ' + document.getElementById('long').tomselect.currentResults.items.length"
                    + " && document.getElementById('long').tomselect.currentResults.items.length > 0");
            run(page, "document.getElementById('long').tomselect.setTextboxValue('');"
                    + " document.getElementById('long').tomselect.trigger('type', '')");
            assertThat(js(page, "document.getElementById('long-ts-status').textContent")).isEmpty();

            // A refused submission marks the control, shows the message, and focuses the first refused field.
            run(page, "document.getElementById('long').tomselect.clear()");
            run(page, "document.getElementById('form').requestSubmit()");
            assertThat(js(page, input + ".getAttribute('aria-invalid')")).isEqualTo("true");
            assertThat(js(page, input + ".getAttribute('aria-describedby')")).startsWith("long-ts-error ");
            assertThat(js(page, "document.getElementById('long-ts-error').hidden")).isEqualTo("false");
            assertThat(js(page, "document.activeElement === " + input)).isEqualTo("true");
            // A choice clears the mark; a change of the select itself is shown by the control.
            run(page, "const s = document.getElementById('long');"
                    + " s.querySelector('option[value=\"o5\"]').selected = true;"
                    + " s.dispatchEvent(new Event('change'))");
            assertThat(js(page, input + ".hasAttribute('aria-invalid')")).isEqualTo("false");
            assertThat(js(page, "document.getElementById('long').tomselect.getValue().join()")).isEqualTo("o5");
            run(page, "document.getElementById('long').dispatchEvent(new Event('change'))");

            // A select outside a form takes the focus on its refusal; a server mark stays.
            assertThat(js(page, "document.getElementById('loose').tomselect.control_input"
                    + ".getAttribute('aria-invalid')")).isEqualTo("true");
            run(page, "document.getElementById('loose').reportValidity()");
            assertThat(js(page, "document.activeElement === document.getElementById('loose').tomselect"
                    + ".control_input")).isEqualTo("true");
        }

        @Test
        void theAutomaticModeFollowsTheSwapsOfHtmx() {
            Page page = open("<div id=\"area\"><select id=\"first\" aria-label=\"First\">" + options(25)
                    + "</select></div>", "");

            // New content is enhanced; swapped options are read again; a removed select is destroyed.
            run(page, "const area = document.getElementById('area');"
                    + " area.insertAdjacentHTML('beforeend', '<select id=\"second\" aria-label=\"Second\">"
                    + options(25).replace("'", "\\'") + "</select>');"
                    + " area.dispatchEvent(new CustomEvent('htmx:after:settle', { bubbles: true }))");
            assertThat(js(page, "!!document.getElementById('second').tomselect")).isEqualTo("true");
            run(page, "const s = document.getElementById('second');"
                    + " s.innerHTML = '<option value=\"n1\" selected>New</option>';"
                    + " s.dispatchEvent(new CustomEvent('htmx:after:settle', { bubbles: true }))");
            assertThat(js(page, "Object.keys(document.getElementById('second').tomselect.options).join()"))
                    .isEqualTo("n1");
            assertThat(js(page, "document.getElementById('second-ts-value').textContent")).isEqualTo("New");
            run(page, "document.getElementById('first').tomselect.wrapper.remove();"
                    + " document.getElementById('first').remove();"
                    + " document.body.dispatchEvent(new CustomEvent('htmx:after:settle', { bubbles: true }))");
            assertThat(js(page, "window.TorgSearchableSelects.instances.size")).isEqualTo("1");
            assertThat(js(page, "document.getElementById('first-ts-error')")).isEqualTo("null");
            // A text node is no element; the script ignores it.
            run(page, "document.dispatchEvent(new CustomEvent('htmx:after:settle'))");
        }

        @Test
        void theManualModeUsesTheTextsTheSettingsAndTheAnnounceHookOfTheApplication() {
            Page page = open("""
                    <label for="tags">Tags</label>
                    <select id="tags" multiple><option value="t1" selected>Tag one</option>
                      <option value="t2">Tag two</option></select>
                    """, " data-auto=\"false\" data-hint=\"Hint {0}\" data-results=\"{0} found\""
                    + " data-no-results=\"Nothing\" data-remove=\"Drop {0}\"");

            assertThat(js(page, "!!document.getElementById('tags').tomselect")).isEqualTo("false");
            run(page, "window.announced = []; window.TorgSearchableSelects.announce = t => window.announced.push(t);"
                    + " window.TorgSearchableSelects.enhance(document.getElementById('tags'), {"
                    + " create: input => ({ value: 'new:' + input, text: input }),"
                    + " render: { item: (d, e) => '<div>' + e(d.text)"
                    + " + (String(d.value).startsWith('new:') ? ' <span class=\"badge\">new</span>' : '') + '</div>' }"
                    + " })");
            assertThat(js(page, "window.TorgSearchableSelects.enhance(document.getElementById('tags'))"
                    + " === document.getElementById('tags').tomselect")).isEqualTo("true");
            assertThat(js(page, "document.getElementById('tags-ts-hint').textContent")).isEqualTo("Hint ");
            assertThat(js(page, "document.querySelector('#tags + .ts-wrapper .remove').getAttribute('aria-label')"))
                    .isEqualTo("Drop Tag one");

            run(page, "document.getElementById('tags').tomselect.focus()");
            page.keyboard().type("zzz");
            page.waitForFunction("() => window.announced.includes('0 found')");
            assertThat(js(page, "document.querySelector('#tags + .ts-wrapper .no-results') ? document"
                    + ".querySelector('#tags + .ts-wrapper .no-results').textContent : 'Nothing'"))
                    .isEqualTo("Nothing");
            assertThat(js(page, "document.getElementById('tags-ts-status').textContent")).isEmpty();
            run(page, "document.getElementById('tags').tomselect.createItem('Fresh')");
            assertThat(js(page, "document.getElementById('tags-ts-value').textContent")).isEqualTo("Tag one, Fresh");

            // Running the script again keeps the first registration.
            run(page, "window.first = window.TorgSearchableSelects");
            page.addScriptTag(new Page.AddScriptTagOptions().setUrl(BASE + "searchable-selects.js"));
            assertThat(js(page, "window.first === window.TorgSearchableSelects")).isEqualTo("true");
        }

        @Test
        void withoutTomSelectTheNativeSelectsStay() {
            context = UiBrowser.shared().newContext(UiDevice.DESKTOP);
            Page page = context.newPage();
            page.route(BASE + "**", route -> serve(route, route.request().url().endsWith(".js") ? "" : """
                    <!doctype html><html><body><select id="s">%s</select>
                    <script src="searchable-selects.js"></script></body></html>""".formatted(options(25))));
            page.route(BASE + "searchable-selects.js", route -> serveScript(route, SCRIPT));
            page.navigate(BASE + "page.html");

            assertThat(js(page, "window.TorgSearchableSelects.enhance(document.getElementById('s'))"))
                    .isEqualTo("null");
            assertThat(js(page, "window.TorgSearchableSelects.instances.size")).isEqualTo("0");
        }

        private Page open(final String body, final String attributes) {
            context = UiBrowser.shared().newContext(UiDevice.DESKTOP);
            Page page = context.newPage();
            String html = "<!doctype html><html lang=\"en\"><head><style>.visually-hidden{position:absolute;"
                    + "width:1px;height:1px;overflow:hidden}</style></head><body>" + body
                    + "<script src=\"tom-select.js\"></script><script src=\"searchable-selects.js\"" + attributes
                    + "></script></body></html>";
            page.route(BASE + "page.html", route -> serve(route, html));
            page.route(BASE + "tom-select.js", route -> serveScript(route, TOM_SELECT));
            page.route(BASE + "searchable-selects.js", route -> serveScript(route, SCRIPT));
            page.navigate(BASE + "page.html");
            page.waitForFunction("() => document.readyState === 'complete' && window.TorgSearchableSelects");
            return page;
        }
    }

    private static String options(final int count) {
        StringBuilder html = new StringBuilder();
        for (int i = 1; i <= count; i++) {
            html.append("<option value=\"o").append(i).append("\">Option ").append(i).append("</option>");
        }
        return html.toString();
    }

    private static void serve(final Route route, final String html) {
        route.fulfill(new Route.FulfillOptions().setStatus(200).setContentType("text/html; charset=utf-8").setBody(html));
    }

    private static void serveScript(final Route route, final String resource) {
        try {
            route.fulfill(new Route.FulfillOptions().setStatus(200).setContentType("application/javascript; charset=utf-8")
                    .setBody(new PathMatchingResourcePatternResolver().getResources("classpath*:" + resource)[0]
                            .getContentAsString(StandardCharsets.UTF_8)));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String js(final Page page, final String expression) {
        return String.valueOf(page.evaluate("() => (" + expression + ")"));
    }

    private static void run(final Page page, final String statement) {
        page.evaluate("() => { " + statement + "; }");
    }
}
