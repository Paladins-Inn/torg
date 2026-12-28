/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.content.message.UserToasts;
import de.paladinsinn.torg.dcis.web.model.Notice;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * An HTMX request for a missing object stays on its page (ADR-024): {@code 404} without a body and without
 * {@code HX-Redirect}, with the header {@code HX-Trigger} that shows the toast and the error mark in place. The answer
 * is the same with or without a last page, and for an unknown path, so it tells nothing about the existence.
 */
class NoticeInPlaceRedirectsTest {
    private static MockHttpServletRequest htmx(final String path) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/dcis" + path);
        request.setContextPath("/dcis");
        request.addHeader("HX-Request", "true");
        return ToastContext.in(request);
    }

    private static void assertInPlace(final MockHttpServletResponse response) {
        assertThat(response.getStatus()).isEqualTo(404);
        assertThat(response.getHeader(UserToasts.HX_TRIGGER)).contains("\"code\":\"not-found\"");
        assertThat(response.getHeader(NoticeRedirects.HX_REDIRECT)).isNull();
        assertThat(response.getHeader("Location")).isNull();
        assertThat(response.getContentLength()).isZero();
    }

    @Test
    void anHtmxRequestForAMissingObjectShowsTheNotificationInPlace() {
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThat(NoticeRedirects.notFound(htmx("/briefings/x"), response)).isNull();

        assertInPlace(response);
    }

    @Test
    void theLastPageDoesNotChangeTheAnswer() {
        MockHttpServletRequest request = htmx("/user-profile/x/briefings");
        request.addHeader("Referer", "http://localhost/dcis/user-profile/x");
        MockHttpServletResponse response = new MockHttpServletResponse();

        NoticeRedirects.notFound(request, response);

        assertInPlace(response);
    }

    @Test
    void anUnknownPathOfAnHtmxRequestGivesTheSameAnswer() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        NoResourceFoundException missing = new NoResourceFoundException(org.springframework.http.HttpMethod.GET,
                "/dcis/x", "x");

        assertThat(new NotFoundPagesAdvice().unknownPath(missing, htmx("/no-such-page"), response)).isNull();

        assertInPlace(response);
    }

    @Test
    void aPageThatNeedsALoginStillLeadsHtmxToTheHomePage() {
        MockHttpServletResponse response = new MockHttpServletResponse();

        NoticeRedirects.send(htmx("/briefings"), response, Notice.LOGIN_REQUIRED,
                org.springframework.http.HttpStatus.UNAUTHORIZED);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getHeader(NoticeRedirects.HX_REDIRECT)).isEqualTo("/dcis/?notice=login-required");
        assertThat(response.getHeader(UserToasts.HX_TRIGGER)).isNull();
    }
}
