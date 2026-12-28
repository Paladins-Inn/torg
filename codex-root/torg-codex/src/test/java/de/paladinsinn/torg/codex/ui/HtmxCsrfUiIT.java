/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.ui;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static de.paladinsinn.torg.core.test.ui.UiDevice.DESKTOP;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The CSRF token of the htmx requests of the Torg Codex with the running application (ADR-020, ADR-058, ADR-064): the
 * shared script {@code /torg/js/csrf.js} adds the token of the page to a change, and without the token the server
 * refuses the change.
 */
class HtmxCsrfUiIT extends CodexUiTestSupport {
    private static final int BAD_REQUEST = 400;
    private static final int FORBIDDEN = 403;
    private static final String SCRIPTS_LOADED = "() => window.htmx && window.TorgCsrf";
    private static final String FORM = "form:has(#torg-up-name)";
    /** Turns the edit form of the own profile into an htmx form whose only CSRF token is the one of the script. */
    private static final String AS_HTMX_FORM = "form => { form.querySelector('input[name=_csrf]').remove();"
            + " form.setAttribute('hx-post', form.getAttribute('action')); form.setAttribute('hx-swap', 'none');"
            + " window.htmx.process(form); }";

    @ParameterizedTest(name = "token in the page = {0}")
    @ValueSource(booleans = {true, false})
    void anHtmxChangeNeedsTheTokenOfThePage(final boolean token) {
        Page page = open(CodexPersonas.editor("csrf-ui-editor", "csrf-ui-a"), DESKTOP, "/user-profile/me");
        page.navigate(page.locator("a[href$='/edit']").first().evaluate("link => link.href").toString());
        page.waitForFunction(SCRIPTS_LOADED);
        if (!token) {
            page.evaluate("() => document.querySelector('meta[name=_csrf]').remove()");
        }
        page.locator(FORM).evaluate(AS_HTMX_FORM);

        Response answer = page.waitForResponse(response -> "POST".equals(response.request().method()),
                () -> page.locator(FORM + " button[type=submit]").click());

        assertThat(answer.request().headers()).containsKey("hx-request");
        assertThat(answer.request().headers().containsKey("x-csrf-token")).isEqualTo(token);
        if (token) {
            assertThat(answer.status()).isLessThan(BAD_REQUEST);
        } else {
            assertThat(answer.status()).isEqualTo(FORBIDDEN);
        }
    }
}
