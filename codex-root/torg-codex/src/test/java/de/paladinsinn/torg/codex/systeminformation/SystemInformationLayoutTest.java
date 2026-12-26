/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.systeminformation;

import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.web.codex.model.NavContextViewModel;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationCaller;
import de.paladinsinn.torg.core.content.article.ArticleRenderer;
import de.paladinsinn.torg.core.content.systeminformation.SystemInformationBar;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformation;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.context.support.StaticWebApplicationContext;
import org.springframework.web.servlet.DispatcherServlet;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Both layouts of the Torg Codex place the bar of the system information directly above the content (ADR-059), for
 * visitors without a login too, and show nothing without a message. The admin sidebar offers the menu entry only to
 * admins.
 */
class SystemInformationLayoutTest {
    private static final String BAR = "id=\"torg-system-information\"";

    @AfterEach
    void clear() {
        RequestContextHolder.resetRequestAttributes();
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
    }

    /** The menu group Administration appears only for an OpenID Connect sign-in (ADR-064). */
    private static void oidcSignIn() {
        var token = new org.springframework.security.oauth2.core.oidc.OidcIdToken("id", Instant.now(),
                Instant.now().plusSeconds(60), Map.of("sub", "synthetic-subject", "iss", "https://issuer.example.test"));
        var user = new org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser(java.util.List.of(), token);
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken(user,
                        java.util.List.of(), "sso"));
    }

    private static void request(final boolean message, final boolean admin) {
        var context = new StaticWebApplicationContext();
        var shown = message
                ? Optional.of(SystemInformation.builder().texts(Map.of("en", "Maintenance on **Friday**")).build())
                : Optional.<SystemInformation>empty();
        context.getBeanFactory().registerSingleton("bar", new SystemInformationBar(() -> shown, new ArticleRenderer(),
                "en", Duration.ofSeconds(30), Clock.fixed(Instant.parse("2026-12-24T12:00:00Z"), java.time.ZoneOffset.UTC)));
        var callers = mock(CodexSystemInformationCallers.class);
        when(callers.current()).thenReturn(new SystemInformationCaller("u", admin));
        context.getBeanFactory().registerSingleton("callers", callers);
        var request = new MockHttpServletRequest();
        request.setAttribute(DispatcherServlet.WEB_APPLICATION_CONTEXT_ATTRIBUTE, context);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    private static String render(final String template, final Map<String, Object> params) {
        var all = new HashMap<>(params);
        all.put("content", (gg.jte.Content) out -> out.writeContent("<p>Body</p>"));
        var output = new StringOutput();
        TemplateEngine.createPrecompiled(ContentType.Html).render(template, all, output);
        return output.toString();
    }

    private static Map<String, Object> reader() {
        return Map.of("nav", NavContextViewModel.create(CatalogArea.PUBLICATION, false));
    }

    @Test
    void theReaderLayoutShowsTheBarAboveTheContentForAnonymousVisitors() {
        request(true, false);

        String html = render("codex/layout/page.jte", reader());

        assertThat(html).contains(BAR, "Maintenance on <strong>Friday</strong>");
        assertThat(html.indexOf(BAR)).isLessThan(html.indexOf("<main id=\"codex-main\""));
    }

    @Test
    void theAdminLayoutShowsTheBarAboveTheContent() {
        request(true, true);

        String html = render("admin/layout/page.jte", Map.of());

        assertThat(html).contains(BAR, "Maintenance on <strong>Friday</strong>");
        assertThat(html.indexOf(BAR)).isLessThan(html.indexOf("<main id=\"admin-main\""));
    }

    @Test
    void noLayoutShowsABarWithoutAMessageOrWithoutTheFunction() {
        request(false, false);
        assertThat(render("codex/layout/page.jte", reader())).doesNotContain(BAR);
        assertThat(render("admin/layout/page.jte", Map.of())).doesNotContain(BAR);

        RequestContextHolder.resetRequestAttributes();
        assertThat(render("codex/layout/page.jte", reader())).doesNotContain(BAR);
    }

    @Test
    void theAdminSidebarOffersTheMenuEntryOnlyToAdmins() {
        oidcSignIn();
        request(false, true);
        assertThat(render("admin/layout/page.jte", Map.of()))
                .contains("id=\"admin-system-information\" href=\"/admin/system-information\">System information</a>");

        request(false, false);
        assertThat(render("admin/layout/page.jte", Map.of())).doesNotContain("/admin/system-information");
    }
}
