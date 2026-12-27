/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.ui;

import com.microsoft.playwright.Page;
import de.paladinsinn.torg.core.test.ui.UiDevice;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.jdbc.Sql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.AFTER_TEST_CLASS;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.BEFORE_TEST_CLASS;

/**
 * The catalog of the reader with real key presses of Playwright (ADR-058): the focus stays on a sort link and on the
 * pager after the HTMX swap of the results (A11Y-18), a failed request outside the results shows the toast "Request
 * failed" and announces it through the one live region of the layout, a failed request of the results shows no toast
 * (A11Y-19), a swapped element outside the results announces its data-announce (A11Y-20), and a closed toast gives
 * the focus to the main landmark (A11Y-15). The shard list holds 260 synthetic shards, three pages of 100 entries.
 */
@Sql(scripts = "/sql/catalog-keyboard-ui-seed.sql", executionPhase = BEFORE_TEST_CLASS)
@Sql(scripts = "/sql/catalog-keyboard-ui-cleanup.sql", executionPhase = AFTER_TEST_CLASS)
class CatalogKeyboardUiIT extends CodexUiTestSupport {
    private static final String SHARDS = "/shards?size=100";
    private static final String ACTIVE = "document.activeElement";
    private static final String CURRENT_PAGE = "document.querySelector('#catalog-pagination [aria-current=\"page\"]')";

    @Test
    void theFocusStaysOnTheSortLinkAndThePagerAfterTheSwap() {
        Page page = open(CodexPersonas.ANONYMOUS, UiDevice.DESKTOP, SHARDS);
        ready(page);

        // A sort link keeps the focus by its stable id.
        run(page, "document.getElementById('catalog-sort-name').focus()");
        page.keyboard().press("Enter");
        await(page, "document.querySelector('th[aria-sort=\"descending\"]') !== null");
        await(page, ACTIVE + ".id === 'catalog-sort-name'");
        assertThat(js(page, "document.querySelectorAll('#catalog-sort-name .codex-sort-icon[aria-hidden=\"true\"]')"
                + ".length")).isEqualTo("1");

        // A pager link that is on the next page as well keeps the focus by its accessible name.
        run(page, "document.querySelector('#catalog-pagination a[aria-label=\"Page 2 of 3\"]').focus()");
        page.keyboard().press("Enter");
        await(page, CURRENT_PAGE + " && " + CURRENT_PAGE + ".textContent.trim() === '2'");
        await(page, ACTIVE + ".getAttribute('aria-label') === 'Page 2 of 3'");

        // A pager link that is gone after the swap gives the focus to the current page.
        run(page, "document.querySelector('#catalog-pagination a[aria-label=\"Previous page\"]').focus()");
        page.keyboard().press("Enter");
        await(page, CURRENT_PAGE + " && " + CURRENT_PAGE + ".textContent.trim() === '1'");
        await(page, ACTIVE + " === " + CURRENT_PAGE);
        // The results announce themselves in the status region of the catalog, not in the live region of the layout.
        assertThat(js(page, "document.getElementById('codex-live').textContent")).isEmpty();
    }

    @Test
    void aSwappedElementOutsideTheResultsAnnouncesItsText() {
        Page page = open(CodexPersonas.ANONYMOUS, UiDevice.DESKTOP, SHARDS);
        ready(page);
        page.route("**/ui-test/fragment", route -> route.fulfill(new com.microsoft.playwright.Route.FulfillOptions()
                .setStatus(200).setContentType("text/html")
                .setBody("<p data-announce=\"3 user profiles found\">Profiles</p>")));
        run(page, "document.getElementById('codex-main')"
                + ".insertAdjacentHTML('beforeend', '<div id=\"ui-test-slot\"></div>')");

        run(page, "htmx.ajax('GET', '/ui-test/fragment', { target: '#ui-test-slot' })");
        await(page, "document.getElementById('codex-live').textContent === '3 user profiles found'");
    }

    @Test
    void aFailedRequestOutsideTheResultsShowsAndAnnouncesAToast() {
        Page page = open(CodexPersonas.ANONYMOUS, UiDevice.DESKTOP, SHARDS);
        ready(page);
        page.route("**/ui-test/network-error", route -> route.abort());
        page.route("**/ui-test/server-error", route -> route.fulfill(new com.microsoft.playwright.Route.FulfillOptions()
                .setStatus(500).setBody("failure")));

        // The live region is empty at page load.
        assertThat(js(page, "(() => { const r = document.getElementById('codex-live');"
                + " return r.getAttribute('role') + '|' + r.getAttribute('aria-live') + '|' + r.textContent; })()"))
                .isEqualTo("status|polite|");

        // A failed request of the results reports itself in the status region of the catalog, without a toast.
        run(page, "htmx.ajax('GET', '/ui-test/server-error', { target: '#catalog-results' })");
        await(page, "document.getElementById('catalog-status').textContent.includes('Could not update results')");
        assertThat(js(page, "document.querySelectorAll('[data-torg-toast-code=\"request-failed\"]').length")).isEqualTo("0");

        // A network error elsewhere shows the sticky error toast and announces it.
        run(page, "htmx.ajax('GET', '/ui-test/network-error', { target: '#codex-main', swap: 'none' })");
        await(page, "document.querySelector('[data-torg-toast-code=\"request-failed\"].show') !== null");
        await(page, "document.getElementById('codex-live').textContent"
                + " === 'Request failed: The request could not be completed. Please try again.'");
        assertThat(js(page, "document.querySelector('[data-torg-toast-code=\"request-failed\"]').getAttribute('data-bs-autohide')"))
                .isEqualTo("false");
        assertThat(js(page, "document.querySelector('[data-torg-toast-code=\"request-failed\"]').hasAttribute('role')"))
                .isEqualTo("false");

        // A server error elsewhere does not add a second toast.
        run(page, "document.getElementById('codex-live').textContent = 'stale'");
        run(page, "htmx.ajax('GET', '/ui-test/server-error', { target: '#codex-main' })");
        await(page, "document.getElementById('codex-live').textContent.startsWith('Request failed')");
        assertThat(js(page, "document.querySelectorAll('[data-torg-toast-code=\"request-failed\"]').length")).isEqualTo("1");

        // Closing the focused toast moves the focus to the main landmark, not to the body.
        run(page, "document.querySelector('[data-torg-toast-code=\"request-failed\"] .btn-close').focus()");
        page.keyboard().press("Enter");
        await(page, "document.querySelector('[data-torg-toast-code=\"request-failed\"]') === null");
        await(page, ACTIVE + ".id === 'codex-main'");
    }

    private static void ready(final Page page) {
        page.waitForFunction("() => document.readyState === 'complete' && window.htmx"
                + " && document.getElementById('catalog-pagination')");
    }

    /** Evaluates a JavaScript expression in the page and returns its value as text. */
    private static String js(final Page page, final String expression) {
        return String.valueOf(page.evaluate("() => (" + expression + ")"));
    }

    /** Runs a JavaScript statement in the page for its effect. */
    private static void run(final Page page, final String statement) {
        page.evaluate("() => { " + statement + "; }");
    }

    /** Waits until a JavaScript expression in the page is true. */
    private static void await(final Page page, final String condition) {
        page.waitForFunction("() => (" + condition + ")");
    }
}
