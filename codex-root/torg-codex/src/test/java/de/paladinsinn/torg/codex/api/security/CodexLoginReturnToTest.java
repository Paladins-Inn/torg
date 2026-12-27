/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.security;

import de.paladinsinn.torg.core.security.web.UserProfileWebSettings;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.context.support.GenericWebApplicationContext;
import org.springframework.web.servlet.DispatcherServlet;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The page of origin of the OIDC sign-in of the Torg Codex (ADR-064): the reader pages count, the endpoints of the
 * sign-in, the APIs, the assets, and the static resources do not, and the sign-in link of the user menu names the
 * current page.
 */
class CodexLoginReturnToTest {
    private static final String START = "/admin/oauth2/authorization/sso";
    private static final UserProfileWebSettings WEB = new UserProfileWebSettings("/user-profile",
            "codex/layout/userProfile", START, "X-API-Key", "/codex link", 20);

    @AfterEach
    void clear() {
        RequestContextHolder.resetRequestAttributes();
        SecurityContextHolder.clearContext();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/", "/spells", "/spells/fireball?x=1", "/articles/credits", "/user-profile",
            "/user-profile/me", "/admin", "/admin/catalog/spells?q=a"})
    void readerAndAdminPagesCount(final String page) {
        assertThat(CodexLoginReturnTo.PAGES.validate(page)).contains(page);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/spells", "/api/admin/user-profile", "/admin/oauth2/authorization/sso",
            "/admin/login/oauth2/code/sso", "/login", "/logout", "/error", "/notifications/stream", "/library/reload",
            "/gated/core/a", "/decks/x/cards-jpg.zip", "/images/1", "/admin/images", "/themes/codex/app.css",
            "/js/app", "/robots.txt", "/actuator/health", "/v3/api-docs", "/swagger-ui/index.html", "/discord/x"})
    void otherTargetsDoNot(final String target) {
        assertThat(CodexLoginReturnTo.PAGES.validate(target)).isEmpty();
    }

    @Test
    void theSignInLinkNamesTheGivenPage() {
        assertThat(CodexAdministration.menu(null, WEB, null, null, auth -> false, "/spells?page=2").ssoSignIn())
                .isEqualTo(START + "?returnTo=%2Fspells%3Fpage%3D2");
        assertThat(CodexAdministration.menu(null, WEB, null, null, auth -> false, null).ssoSignIn())
                .isEqualTo(START);
    }

    @Test
    void theSignInLinkOfARequestNamesTheCurrentPage() {
        var context = new GenericWebApplicationContext();
        context.registerBean(UserProfileWebSettings.class, () -> WEB);
        context.refresh();
        var request = new MockHttpServletRequest("GET", "/spells/fireball");
        request.setQueryString("from=list");
        request.setAttribute(DispatcherServlet.WEB_APPLICATION_CONTEXT_ATTRIBUTE, context);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        assertThat(CodexAdministration.menu().ssoSignIn())
                .isEqualTo(START + "?returnTo=%2Fspells%2Ffireball%3Ffrom%3Dlist");

        request.setRequestURI("/error");
        assertThat(CodexAdministration.menu().ssoSignIn()).isEqualTo(START);
    }
}
