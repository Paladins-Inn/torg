/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.content.message.UserToasts;
import de.paladinsinn.torg.dcis.web.model.Notice;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The redirects to the home page with a notification: {@code 303 See Other} for the browser, {@code HX-Redirect}
 * with the original status for HTMX, and the entry point and the advice that use them.
 */
class NoticeRedirectsTest {
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    private static MockHttpServletRequest request(final String method, final String path) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, "/dcis" + path);
        request.setContextPath("/dcis");
        return ToastContext.in(request);
    }

    @Test
    void theBrowserIsSentToTheHomePageWithSeeOther() {
        NoticeRedirects.send(request("POST", "/missions/x/delete"), response, Notice.LOGIN_REQUIRED,
                HttpStatus.UNAUTHORIZED);

        assertThat(response.getStatus()).isEqualTo(303);
        assertThat(response.getHeader("Location")).isEqualTo("/dcis/?notice=login-required");
        assertThat(response.getHeader(NoticeRedirects.HX_REDIRECT)).isNull();
    }

    @Test
    void aSignedInUserWithoutASessionGetsTheCodeInTheRedirect() {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("user", "x"));
        try {
            NoticeRedirects.notFound(request("GET", "/briefings/x"), response);
        } finally {
            SecurityContextHolder.clearContext();
        }

        assertThat(response.getHeader("Location")).isEqualTo("/dcis/?notice=not-found");
    }

    @Test
    void htmxGetsTheOriginalStatusAndTheHeaderOfItsRedirect() {
        MockHttpServletRequest request = request("GET", "/operative/x/briefings");
        request.addHeader("HX-Request", "true");

        assertThat(NoticeRedirects.notFound(request, response)).isNull();

        assertThat(response.getStatus()).isEqualTo(404);
        assertThat(response.getHeader(UserToasts.HX_TRIGGER)).contains("\"code\":\"not-found\"");
        assertThat(response.getHeader(NoticeRedirects.HX_REDIRECT)).isNull();
        assertThat(response.getHeader("Location")).isNull();
    }

    @Test
    void aMissingPageLeadsBackToTheLastPageWithTheNotification() {
        MockHttpServletRequest request = request("GET", "/briefings/x");
        request.addHeader("Referer", "http://localhost/dcis/briefings?mine=true&notice=not-found");

        assertThat(NoticeRedirects.notFound(request, response)).isNull();

        assertThat(response.getStatus()).isEqualTo(303);
        assertThat(response.getHeader("Location")).isEqualTo("/dcis/briefings?mine=true&notice=not-found");
    }

    @Test
    void aMissingPageWithARefererOfAnotherSiteLeadsToTheHomePage() {
        MockHttpServletRequest request = request("GET", "/briefings/x");
        request.addHeader("Referer", "https://evil.example.invalid/dcis/briefings");

        NoticeRedirects.notFound(request, response);

        assertThat(response.getHeader("Location")).isEqualTo("/dcis/?notice=not-found");
    }

    @Test
    void htmxStaysOnItsPageEvenWithALastPage() {
        // the page of the fragment is still open; loading it again could repeat the failing request without end
        MockHttpServletRequest request = request("GET", "/user-profile/x/briefings");
        request.addHeader("HX-Request", "true");
        request.addHeader("Referer", "http://localhost/dcis/user-profile/x");

        NoticeRedirects.notFound(request, response);

        assertThat(response.getStatus()).isEqualTo(404);
        assertThat(response.getHeader(UserToasts.HX_TRIGGER)).contains("\"code\":\"not-found\"");
        assertThat(response.getHeader(NoticeRedirects.HX_REDIRECT)).isNull();
        assertThat(response.getHeader("Location")).isNull();
    }

    @Test
    void aPageThatNeedsALoginLeadsToTheHomePageAndOtherRequestsAnswerUnauthorized() {
        LoginRequiredEntryPoint entryPoint = new LoginRequiredEntryPoint();

        entryPoint.commence(request("GET", "/briefings"), response, null);
        assertThat(response.getStatus()).isEqualTo(303);
        assertThat(response.getHeader("Location")).isEqualTo("/dcis/?notice=login-required");

        MockHttpServletResponse htmx = new MockHttpServletResponse();
        MockHttpServletRequest fragment = request("GET", "/operative/x/briefings");
        fragment.addHeader("HX-Request", "true");
        entryPoint.commence(fragment, htmx, null);
        assertThat(htmx.getStatus()).isEqualTo(401);
        assertThat(htmx.getHeader(NoticeRedirects.HX_REDIRECT)).isEqualTo("/dcis/?notice=login-required");

        MockHttpServletResponse resource = new MockHttpServletResponse();
        entryPoint.commence(request("GET", "/css/missing.css"), resource, null);
        assertThat(resource.getStatus()).isEqualTo(401);
        assertThat(resource.getHeader("Location")).isNull();
        assertThat(resource.getHeader(NoticeRedirects.HX_REDIRECT)).isNull();
    }

    @Test
    void anUnknownPageLeadsToTheHomePageAndAnUnknownResourceKeepsItsException() throws Exception {
        NotFoundPagesAdvice advice = new NotFoundPagesAdvice();
        NoResourceFoundException missing = new NoResourceFoundException(org.springframework.http.HttpMethod.GET,
                "/dcis/x", "x");

        assertThat(advice.unknownPath(missing, request("GET", "/no-such-page"), response)).isNull();
        assertThat(response.getStatus()).isEqualTo(303);
        assertThat(response.getHeader("Location")).isEqualTo("/dcis/?notice=not-found");

        assertThatThrownBy(() -> advice.unknownPath(missing, request("GET", "/js/missing.js"),
                new MockHttpServletResponse())).isSameAs(missing);
        assertThatThrownBy(() -> advice.unknownPath(missing, request("GET", "/api/no-such-resource"),
                new MockHttpServletResponse())).isSameAs(missing);
    }
}
