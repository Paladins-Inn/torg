/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

class LandingPageSuccessHandlerTest {
    private final LandingPageSuccessHandler handler = new LandingPageSuccessHandler(new HttpSessionRequestCache(),
            auth -> auth.getAuthorities().isEmpty() ? "/" : "/user-profile");

    @Test
    void withoutASavedRequestTheLandingPageOfTheUserDecides() throws Exception {
        var admin = new MockHttpServletResponse();
        handler.onAuthenticationSuccess(new MockHttpServletRequest("GET", "/login/oauth2/code/sso"), admin,
                new TestingAuthenticationToken("admin", null, "ROLE_ADMIN"));
        assertThat(admin.getRedirectedUrl()).isEqualTo("/user-profile");

        var user = new MockHttpServletResponse();
        handler.onAuthenticationSuccess(new MockHttpServletRequest("GET", "/login/oauth2/code/sso"), user,
                new TestingAuthenticationToken("user", null, List.of()));
        assertThat(user.getRedirectedUrl()).isEqualTo("/");
    }

    @Test
    void thePageOfOriginWinsAndIsUsedOnce() throws Exception {
        var start = new MockHttpServletRequest("GET", "/oauth2/authorization/sso");
        start.setParameter(LoginReturnTo.PARAMETER, "/missions?page=2");
        LoginReturnTo.excluding(List.of()).save(start);
        var callback = new MockHttpServletRequest("GET", "/ctx/login/oauth2/code/sso");
        callback.setContextPath("/ctx");
        callback.setSession(start.getSession());
        var response = new MockHttpServletResponse();

        handler.onAuthenticationSuccess(callback, response, new TestingAuthenticationToken("admin", null, "ROLE_ADMIN"));

        assertThat(response.getRedirectedUrl()).isEqualTo("/ctx/missions?page=2");
        assertThat(callback.getSession().getAttribute(LoginReturnTo.SAVED_REQUEST_ATTRIBUTE)).isNull();
    }

    @Test
    void bothCollaboratorsAreRequired() {
        var cache = new HttpSessionRequestCache();
        assertThatNullPointerException().isThrownBy(() -> new LandingPageSuccessHandler(null, auth -> "/"));
        assertThatNullPointerException().isThrownBy(() -> new LandingPageSuccessHandler(cache, null));
    }
}
