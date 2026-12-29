/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n.consent;

import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Route;
import com.microsoft.playwright.options.Cookie;
import de.paladinsinn.torg.core.test.ui.UiBrowser;
import de.paladinsinn.torg.core.test.ui.UiDevice;
import de.paladinsinn.torg.core.test.ui.UiTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** The modal consent dialog and the time zone script in a real browser (ADR-058, ADR-067). */
@UiTest
class CookieConsentScriptTest {
    private static final String BASE = "http://torg.test";
    private static final String MODAL = "() => document.getElementById('torg-cookies').matches(':modal')";

    private BrowserContext context;

    @AfterEach
    void close() {
        context.close();
    }

    private Page open(final UiDevice device, final CookieConsent consent, final boolean parameter,
                      final boolean script) {
        context = UiBrowser.shared().newContext(device);
        var page = context.newPage();
        serve(page, consent, parameter, script);
        return page;
    }

    private static void serve(final Page page, final CookieConsent consent, final boolean parameter,
                              final boolean script) {
        var request = new MockHttpServletRequest("GET", "/page");
        if (parameter) {
            request.setQueryString("cookie-settings=open");
            request.setParameter("cookie-settings", "open");
        }
        CookieConsentView.of(request, consent, false).applyTo(request);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        String dialog;
        try {
            dialog = CookieConsentWebTest.dialog();
        } finally {
            RequestContextHolder.resetRequestAttributes();
        }
        page.route(BASE + "/**", route -> {
            String path = route.request().url().substring(BASE.length());
            if (path.startsWith("/torg/")) {
                fulfill(route, path.endsWith(".css") ? "text/css" : "application/javascript",
                        script || path.endsWith(".css") ? resource(path) : "");
            } else {
                fulfill(route, "text/html", "<!doctype html><html lang=\"en\"><head>"
                        + "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">"
                        + "<title>Page</title>"
                        + "<link rel=\"stylesheet\" href=\"/torg/css/cookies.css\"></head><body>" + dialog
                        + "<button id=\"page\" onclick=\"this.textContent='used'\">Page</button>"
                        + "<div style=\"height: 3000px\"></div>"
                        + "<script src=\"/torg/js/time-zone.js\"></script></body></html>");
            }
        });
        page.navigate(BASE + "/page" + (parameter ? "?cookie-settings=open" : ""));
    }

    private static void fulfill(final Route route, final String type, final String body) {
        route.fulfill(new Route.FulfillOptions().setStatus(200).setContentType(type + "; charset=utf-8").setBody(body));
    }

    private static String resource(final String path) {
        try {
            return new ClassPathResource("META-INF/resources" + path).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @ParameterizedTest
    @EnumSource(UiDevice.class)
    void theDialogLocksThePageOnEveryDevice(final UiDevice device) {
        Page page = open(device, CookieConsent.UNDECIDED, false, true);

        assertThat(page.evaluate(MODAL)).isEqualTo(true);
        assertThat(page.evaluate("() => { const b = document.getElementById('torg-cookies').getBoundingClientRect();"
                + " return b.left >= 0 && b.top >= 0 && b.right <= innerWidth && b.bottom <= innerHeight; }"))
                .isEqualTo(true);
        assertThat(page.locator(".torg-cookies-actions button").count()).isEqualTo(3);
        for (var button : page.locator(".torg-cookies-actions button").all()) {
            var box = button.boundingBox();
            assertThat(box.y + box.height).isLessThanOrEqualTo(page.viewportSize().height);
        }
        // The button of the page is below the filter: the element at its centre belongs to the dialog.
        assertThat(page.evaluate("() => { const b = document.getElementById('page').getBoundingClientRect();"
                + " return document.elementFromPoint(b.x + 2, b.y + 2).id !== 'page'; }")).isEqualTo(true);
    }

    @Test
    void escapeNeverClosesTheLockedDialog() {
        Page page = open(UiDevice.DESKTOP, CookieConsent.UNDECIDED, false, true);

        for (int i = 0; i < 4; i++) {
            page.keyboard().press("Escape");
        }
        page.mouse().click(2, 2);
        page.evaluate("() => document.getElementById('torg-cookies').close()");
        page.waitForFunction(MODAL);

        for (int i = 0; i < 20; i++) {
            page.keyboard().press("Tab");
            assertThat(page.evaluate("() => document.activeElement.id")).isNotEqualTo("page");
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void aDecidedVisitorClosesTheDialogWithoutAChoice(final boolean escape) {
        Page page = open(UiDevice.DESKTOP, CookieConsent.of(true, false), true, true);
        assertThat(page.locator("#torg-cookies-dialog-language").isChecked()).isTrue();
        assertThat(page.locator("#torg-cookies-dialog-time-zone").isChecked()).isFalse();

        if (escape) {
            page.keyboard().press("Escape");
        } else {
            page.locator("[data-torg-cookies-close]").click();
        }
        page.waitForFunction("() => !document.getElementById('torg-cookies').open");

        page.locator("#page").click();
        assertThat(page.locator("#page").textContent()).isEqualTo("used");
        page.waitForURL(BASE + "/page");
    }

    @Test
    void withoutJavaScriptTheDialogStillCoversThePage() {
        Page page = open(UiDevice.PHONE, CookieConsent.UNDECIDED, false, false);

        assertThat(page.evaluate(MODAL)).isEqualTo(false);
        assertThat(page.locator("#torg-cookies").isVisible()).isTrue();
        assertThat(page.evaluate("() => getComputedStyle(document.getElementById('torg-cookies')).position"))
                .isEqualTo("fixed");
    }

    @Test
    void theTimeZoneNeedsThePermissionAndDisappearsWithoutIt() {
        Page page = open(UiDevice.DESKTOP, CookieConsent.UNDECIDED, false, true);
        assertThat(context.cookies()).isEmpty();

        context.addCookies(List.of(new Cookie("TORG_CONSENT", "1.lang.tz").setUrl(BASE)));
        page.reload();
        assertThat(context.cookies()).extracting(cookie -> cookie.name)
                .containsExactlyInAnyOrder("TORG_CONSENT", "TORG_TZ");

        context.addCookies(List.of(new Cookie("TORG_CONSENT", "1.lang").setUrl(BASE)));
        page.reload();
        assertThat(context.cookies()).extracting(cookie -> cookie.name).containsExactly("TORG_CONSENT");
    }
}
