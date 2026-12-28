/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.web;

import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Route;
import de.paladinsinn.torg.core.test.ui.UiBrowser;
import de.paladinsinn.torg.core.test.ui.UiDevice;
import de.paladinsinn.torg.core.test.ui.UiTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The shared script {@code /torg/js/csrf.js} (ADR-020, ADR-064) on a fixture page: it adds the token of the meta elements
 * to the htmx requests that change something on the own origin, and to no other request. The event of htmx 4 is
 * simulated; the applications test the script with htmx itself.
 */
@UiTest
class CsrfScriptTest {
    private static final String BASE = "http://torg.test/";
    private static final String META = "<meta name=\"_csrf\" content=\"syn-token\">"
            + "<meta name=\"_csrf_header\" content=\"X-SYN\"><meta name=\"_csrf_parameter\" content=\"syn\">";
    private static final String TOKEN = "{\"X-SYN\":\"syn-token\"}";
    private static final String NONE = "{}";
    /** Sends the event that htmx sends before a request, and returns the headers of the request as JSON. */
    private static final String REQUEST = "([method, action]) => { const request = { method, action, headers: {} };"
            + " document.dispatchEvent(new CustomEvent('htmx:config:request', { detail: { ctx: { request } } }));"
            + " return JSON.stringify(request.headers); }";

    private BrowserContext context;

    @AfterEach
    void close() {
        context.close();
    }

    private Page open(final String head) {
        context = UiBrowser.shared().newContext(UiDevice.DESKTOP);
        Page page = context.newPage();
        page.route(BASE + "page.html", route -> route.fulfill(new Route.FulfillOptions().setStatus(200)
                .setContentType("text/html; charset=utf-8").setBody("<!doctype html><html lang=\"en\"><head>" + head
                        + "</head><body><script src=\"csrf.js\"></script></body></html>")));
        page.route(BASE + "csrf.js", route -> route.fulfill(new Route.FulfillOptions().setStatus(200)
                .setContentType("application/javascript; charset=utf-8").setBody(script())));
        page.navigate(BASE + "page.html");
        page.waitForFunction("() => document.readyState === 'complete' && window.TorgCsrf");
        return page;
    }

    private static String script() {
        try {
            return new ClassPathResource("META-INF/resources/torg/js/csrf.js")
                    .getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Object headers(final Page page, final String method, final String action) {
        return page.evaluate(REQUEST, Arrays.asList(method, action));
    }

    @ParameterizedTest
    @ValueSource(strings = {"POST", "post", "PUT", "PATCH", "DELETE"})
    void aRequestThatChangesSomethingCarriesTheToken(final String method) {
        Page page = open(META);

        assertThat(headers(page, method, "/profile")).isEqualTo(TOKEN);
        assertThat(headers(page, method, BASE + "profile")).isEqualTo(TOKEN);
        assertThat(headers(page, method, null)).isEqualTo(TOKEN);
    }

    @Test
    void aReadingRequestAndAnotherOriginNeverGetTheToken() {
        Page page = open(META);

        for (String method : new String[] {null, "GET", "HEAD", "OPTIONS", "TRACE"}) {
            assertThat(headers(page, method, "/profile")).as(method).isEqualTo(NONE);
        }
        for (String action : new String[] {"http://other.test/profile", "//other.test/profile", "https://torg.test/",
            "http://["}) {
            assertThat(headers(page, "POST", action)).as(action).isEqualTo(NONE);
        }
    }

    @Test
    void withoutTheMetaElementsNoRequestGetsAToken() {
        Page page = open("");

        assertThat(headers(page, "POST", "/profile")).isEqualTo(NONE);
        assertThat(page.evaluate("() => TorgCsrf.readToken()")).isNull();
    }

    @Test
    void theNamesOfSpringSecurityAreTheDefault() {
        Page page = open("<meta name=\"_csrf\" content=\"syn-token\">");

        assertThat(headers(page, "POST", "/profile")).isEqualTo("{\"X-CSRF-TOKEN\":\"syn-token\"}");
        assertThat(page.evaluate("() => TorgCsrf.readToken().parameterName")).isEqualTo("_csrf");
    }

    @Test
    void anEventWithoutARequestIsIgnored() {
        Page page = open(META);

        assertThat(page.evaluate("() => { let errors = 0; window.addEventListener('error', () => errors++);"
                + " for (const detail of [null, {}, { ctx: {} }, { ctx: { request: {} } }]) {"
                + " document.dispatchEvent(new CustomEvent('htmx:config:request', { detail })); } return errors; }"))
                .isEqualTo(0);
    }
}
