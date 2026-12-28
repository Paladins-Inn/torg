/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.ui;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Route;
import de.paladinsinn.torg.core.test.ui.LayoutRules;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static de.paladinsinn.torg.core.test.ui.UiDevice.DESKTOP;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Toasts and failed HTMX requests of the DCIS in a real browser (ADR-024, ADR-058, concept {@code accessability.adoc}):
 * the toast with the login stays until closed, and closing a focused toast moves the focus to the main content
 * (A11Y-15); a server error and a network error of an HTMX request show the toast {@code request-failed} and an error
 * mark at the region that the answer would have filled (A11Y-19).
 */
class ToastAndRequestErrorsUiIT extends DcisUiTestSupport {
    private static final String REQUEST_FAILED_NOTICE = "#dcis-toast-container [data-torg-toast-code='request-failed']";
    private static final String REQUEST_FAILED_MARK = "#dcis-results .dcis-error-mark[data-dcis-error-mark="
            + "'request-failed']";

    @Test
    void theToastWithTheLoginStaysAndItsCloseButtonHandsTheFocusToTheMainContent() {
        Page page = open(DcisPersonas.ANONYMOUS, DESKTOP, LOGIN_REQUIRED_HOME);
        Locator toast = page.locator(LOGIN_REQUIRED_NOTICE);
        LayoutRules.assertVisible(toast);

        assertThat(toast).hasAttribute("data-bs-autohide", "false");
        assertThat(toast.evaluate("el => window.bootstrap.Toast.getInstance(el)._config.autohide")).isEqualTo(false);
        LayoutRules.assertVisible(toast.locator("a[href$='" + LOGIN_PATH + "']"));

        toast.locator(".torg-toast-close").focus();
        page.keyboard().press("Enter");

        assertThat(page.locator(LOGIN_REQUIRED_NOTICE)).hasCount(0);
        assertThat(page.evaluate("() => document.activeElement.id")).isEqualTo("dcis-main");
    }

    @Test
    void aServerErrorOfAnHtmxRequestShowsTheToastAndAnErrorMark() {
        Page page = open(DcisPersonas.ANONYMOUS, DESKTOP, "/operative");
        page.route("**/operative?*", route -> {
            if (route.request().headers().containsKey("hx-request")) {
                route.fulfill(new Route.FulfillOptions().setStatus(500).setBody("failed"));
            } else {
                route.resume();
            }
        });

        page.locator("#filter-q").fill(DcisUiData.OPERATIVE_A1_NAME);
        page.locator("#filter-q").press("Enter");

        Locator toast = page.locator(REQUEST_FAILED_NOTICE);
        LayoutRules.assertVisible(toast);
        assertThat(toast).hasAttribute("data-bs-autohide", "false");
        assertThat(toast).containsText("The request did not succeed.");
        LayoutRules.assertVisible(page.locator(REQUEST_FAILED_MARK));
        assertThat(page.locator("#dcis-live")).containsText("The request did not succeed.");

        // A retry removes the mark of the failed request; its new failure sets one mark again, never a second one.
        page.locator("#filter-q").press("Enter");
        assertThat(page.locator(REQUEST_FAILED_MARK)).hasCount(1);
    }

    @Test
    void aNetworkErrorOfAnHtmxRequestShowsTheToastToo() {
        Page page = open(DcisPersonas.ANONYMOUS, DESKTOP, "/operative");
        page.route("**/operative?*", route -> {
            if (route.request().headers().containsKey("hx-request")) {
                route.abort();
            } else {
                route.resume();
            }
        });

        page.locator("#filter-q").fill(DcisUiData.OPERATIVE_A1_NAME);
        page.locator("#filter-q").press("Enter");

        LayoutRules.assertVisible(page.locator(REQUEST_FAILED_NOTICE));
        LayoutRules.assertVisible(page.locator(REQUEST_FAILED_MARK));
    }

    @Test
    void aMissingObjectShowsOnlyItsOwnNotification() {
        Page page = open(DcisPersonas.ANONYMOUS, DESKTOP, "/operative");
        page.route("**/operative?*", route -> {
            if (route.request().headers().containsKey("hx-request")) {
                route.fulfill(new Route.FulfillOptions().setStatus(404)
                        .setHeaders(Map.of("HX-Trigger", "{\"torg:toasts\":{\"toasts\":[{\"severity\":\"info\",\"code\":\"not-found\","
                                + "\"title\":\"Information\",\"text\":\"The page you asked for does not exist.\"}]}}")));
            } else {
                route.resume();
            }
        });

        page.locator("#filter-q").fill(DcisUiData.OPERATIVE_A1_NAME);
        page.locator("#filter-q").press("Enter");

        LayoutRules.assertVisible(page.locator(NOT_FOUND_NOTICE));
        assertThat(page.locator(REQUEST_FAILED_NOTICE)).hasCount(0);
    }
}
