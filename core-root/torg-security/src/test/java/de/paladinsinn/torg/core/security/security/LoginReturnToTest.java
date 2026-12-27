/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.security.web.savedrequest.SavedRequest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

class LoginReturnToTest {
    private static final LoginReturnTo PAGES = LoginReturnTo.excluding(List.of("/api", "/oauth2", "/logout"));

    @ParameterizedTest
    @ValueSource(strings = {"/", "/operative", "/operative/42?page=2&q=a%20b", "/catalog/spells?q=%2F%2Fx",
            "/user-profile?includeLocked=true&includeClosed=true", "/apis", "/a/b-c_d~e"})
    void localPagesCount(final String page) {
        assertThat(PAGES.validate(page)).contains(page);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            // other sites and schemes
            "//evil.example", "//evil.example/path", "https://evil.example", "http:/evil", "javascript:alert(1)",
            "evil.example", "relative/path", "?q=1",
            // backslashes and their encodings
            "/\\evil.example", "\\\\evil.example", "/%5Cevil.example", "/%5cevil",
            // encoded slashes that decode to another site
            "/%2F%2Fevil.example", "/%2f/evil", "/%252F%252Fevil",
            // control characters, spaces, and non-ASCII characters
            "/a\r\nLocation: https://evil", "/%0d%0aSet-Cookie:x", "/a b", "/a\tb", "/%7F", "/café",
            // dot segments, before and after decoding, and matrix parameters
            "/a/../b", "/./a", "/a/%2e%2e/b", "/a/.", "/a;jsessionid=1",
            // fragments and broken escapes
            "/a#b", "/a%zz", "/a%",
            // no pages of the application
            "/api", "/api/operatives", "/oauth2/authorization/sso", "/logout", "/css/app.css", "/favicon.ico"})
    void everythingElseIsIgnored(final String candidate) {
        assertThat(PAGES.validate(candidate)).isEmpty();
    }

    @Test
    void tooLongPagesAreIgnored() {
        String limit = "/" + "a".repeat(LoginReturnTo.MAX_LENGTH - 1);

        assertThat(PAGES.validate(limit)).contains(limit);
        assertThat(PAGES.validate(limit + "a")).isEmpty();
    }

    @Test
    void theApplicationDecidesWhatAPageIs() {
        var onlyHome = new LoginReturnTo("/"::equals);

        assertThat(onlyHome.validate("/?a=b")).contains("/?a=b");
        assertThat(onlyHome.validate("/operative")).isEmpty();
        assertThatNullPointerException().isThrownBy(() -> new LoginReturnTo(null));
    }

    @Test
    void theCurrentPageIsAGetPageRequestBelowTheContextPath() {
        var request = new MockHttpServletRequest("GET", "/ctx/operative/42");
        request.setContextPath("/ctx");
        request.setQueryString("page=2");
        assertThat(PAGES.currentPage(request)).contains("/operative/42?page=2");

        request.setQueryString(null);
        assertThat(PAGES.currentPage(request)).contains("/operative/42");

        request.setRequestURI("/other/operative");
        assertThat(PAGES.currentPage(request)).as("outside the context path").isEmpty();

        var post = new MockHttpServletRequest("POST", "/operative");
        assertThat(PAGES.currentPage(post)).isEmpty();

        var htmx = new MockHttpServletRequest("GET", "/operative");
        htmx.addHeader(LoginReturnTo.HX_REQUEST, "true");
        assertThat(PAGES.currentPage(htmx)).isEmpty();

        assertThat(PAGES.currentPage(new MockHttpServletRequest("GET", "/api/operatives"))).isEmpty();
    }

    @Test
    void theLoginLinkCarriesTheEncodedPage() {
        var request = new MockHttpServletRequest("GET", "/operative/42");
        request.setQueryString("q=a%20b&page=2");

        assertThat(PAGES.loginLink("/oauth2/authorization/sso", request))
                .isEqualTo("/oauth2/authorization/sso?returnTo=%2Foperative%2F42%3Fq%3Da%2520b%26page%3D2");
        assertThat(PAGES.loginLink("/oauth2/authorization/sso", new MockHttpServletRequest("POST", "/x")))
                .isEqualTo("/oauth2/authorization/sso");
        assertThat(LoginReturnTo.link("/start?x=1", "/a")).isEqualTo("/start?x=1&returnTo=%2Fa");
        assertThat(LoginReturnTo.link("/start", null)).isEqualTo("/start");
    }

    @Test
    void aValidPageBecomesTheSavedRequestThatSpringSecurityReads() {
        var request = new MockHttpServletRequest("GET", "/oauth2/authorization/sso");
        request.setParameter(LoginReturnTo.PARAMETER, "/operative/42?page=2");

        assertThat(PAGES.save(request)).isTrue();

        SavedRequest saved = new HttpSessionRequestCache().getRequest(request, new MockHttpServletResponse());
        assertThat(saved).isNotNull();
        assertThat(saved.getRedirectUrl()).isEqualTo("/operative/42?page=2");
    }

    @Test
    void anInvalidOrMissingPageKeepsTheSavedRequest() {
        var request = new MockHttpServletRequest("GET", "/oauth2/authorization/sso");
        request.getSession().setAttribute(LoginReturnTo.SAVED_REQUEST_ATTRIBUTE, "kept");

        assertThat(PAGES.save(request)).isFalse();
        request.setParameter(LoginReturnTo.PARAMETER, "//evil.example");
        assertThat(PAGES.save(request)).isFalse();

        assertThat(request.getSession().getAttribute(LoginReturnTo.SAVED_REQUEST_ATTRIBUTE)).isEqualTo("kept");
    }
}
