/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.web.model.Brand;
import de.paladinsinn.torg.dcis.web.model.ErrorView;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.Notice;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Renders the layout with a notification: it is a Bootstrap toast in the toast region above the content (ADR-024),
 * with the ARIA role, the dismissal, and the colour of its severity, a labelled close button, and the login for
 * visitors who are not signed in.
 */
class NoticeToastTemplateTest {
    private final TemplateEngine engine = TemplateEngine.createPrecompiled(ContentType.Html);
    private final MessageLocalizer t = TestLocalizer.create();

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
    }

    @AfterEach
    void tearDown() {
        LocaleContextHolder.resetLocaleContext();
    }

    private String render(final Notice notice, final boolean signedIn) {
        Frame frame = new Frame(t, "/ctx", "invented-order", new Brand("DCIS", null), List.of(), List.of(), signedIn,
                false, signedIn ? "handler" : null, null, "/ctx/operative", List.of(), notice);
        StringOutput output = new StringOutput();
        engine.render("dcis/pages/error.jte",
                Map.<String, Object>of("view", new ErrorView(frame, "error.forbidden.title", "error.forbidden.text",
                        "/ctx/")), output);
        return output.toString();
    }

    private static String toast(final String html) {
        int start = html.indexOf("id=\"dcis-toast-container\"");
        return html.substring(start, html.indexOf("<main", start));
    }

    @Test
    void theNotificationOfALoginIsAToastThatClosesItselfAndOffersTheLogin() {
        String toast = toast(render(Notice.LOGIN_REQUIRED, false));

        // A11Y-15: the toast with the login link stays until closed (change approved with the order of 2026-12-27).
        assertThat(toast).contains("class=\"toast show torg-toast torg-toast-info border-0 mb-2\"")
                .contains("data-torg-toast-code=\"login-required\"")
                .doesNotContain("role=").doesNotContain("aria-live")
                .contains("data-bs-autohide=\"false\"").contains("data-bs-delay=\"0\"")
                .contains("bi-info-circle-fill").contains("<strong class=\"me-auto\">Information</strong>")
                .contains("data-bs-dismiss=\"toast\" aria-label=\"Close the notification\"")
                .contains("You need to log in to open this page.")
                .contains("href=\"/ctx/oauth2/authorization/sso\"")
                .doesNotContain("alert-info");
    }

    @Test
    void aSignedInUserGetsNoLoginOnTheToast() {
        assertThat(toast(render(Notice.LOGIN_REQUIRED, true))).contains("data-torg-toast-code=\"login-required\"")
                .doesNotContain("oauth2/authorization/sso");
    }

    @Test
    void theNotificationOfAMissingPageOffersNoLogin() {
        assertThat(toast(render(Notice.NOT_FOUND, false))).contains("data-torg-toast-code=\"not-found\"")
                .contains("The page you asked for does not exist.")
                .doesNotContain("oauth2/authorization/sso");
    }

    @Test
    void aFailedLoginIsAWarningToastThatStaysAndOffersTheLoginAgain() {
        String toast = toast(render(Notice.LOGIN_FAILED, false));

        assertThat(toast).contains("class=\"toast show torg-toast torg-toast-warning border-0 mb-2\"")
                .contains("data-torg-toast-code=\"login-failed\"")
                .doesNotContain("role=")
                .contains("data-bs-autohide=\"false\"").contains("data-bs-delay=\"0\"")
                .contains("bi-exclamation-triangle-fill").contains("<strong class=\"me-auto\">Warning</strong>")
                .contains("The login did not succeed. Please try again.")
                .contains("href=\"/ctx/oauth2/authorization/sso\"");
    }

    @Test
    void aPageWithoutNotificationHasAnEmptyToastRegion() {
        String html = render(null, false);

        assertThat(html).contains("id=\"dcis-toast-container\"");
        assertThat(toast(html)).doesNotContain("data-torg-toast-code").doesNotContain("class=\"toast ");
    }
}
