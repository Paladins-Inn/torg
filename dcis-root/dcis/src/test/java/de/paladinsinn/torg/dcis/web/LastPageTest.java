/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.web.model.Notice;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The last page of a request, from its {@code Referer} header: only a page of this site below the context path counts,
 * never another site, a resource, or the failing page itself. The result is a relative path whose {@code notice}
 * parameter is replaced, never repeated.
 */
class LastPageTest {
    private static final String FAILING = "/dcis/briefings/00000000-0000-4000-8000-000000000001";

    private static MockHttpServletRequest request(final String referer) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", FAILING);
        request.setContextPath("/dcis");
        request.setScheme("https");
        request.setServerName("dcis.example.invalid");
        request.setServerPort(443);
        if (referer != null) {
            request.addHeader("Referer", referer);
        }
        return request;
    }

    private static String lastPage(final String referer) {
        return LastPage.withNotice(request(referer), Notice.NOT_FOUND).orElse(null);
    }

    @Test
    void aPageOfThisSiteIsTheLastPageWithTheNotification() {
        assertThat(lastPage("https://dcis.example.invalid/dcis/briefings"))
                .isEqualTo("/briefings?notice=not-found");
        assertThat(lastPage("https://DCIS.example.invalid:443/dcis/missions?q=raid&page=2"))
                .isEqualTo("/missions?q=raid&page=2&notice=not-found");
        assertThat(lastPage("https://dcis.example.invalid/dcis/"))
                .isEqualTo("/?notice=not-found");
    }

    @Test
    void anOldNotificationOfTheLastPageIsReplacedAndNeverRepeated() {
        assertThat(lastPage("https://dcis.example.invalid/dcis/missions?notice=not-found"))
                .isEqualTo("/missions?notice=not-found");
        assertThat(lastPage("https://dcis.example.invalid/dcis/missions?q=a&notice=login-required&&notice&page=2"))
                .isEqualTo("/missions?q=a&page=2&notice=not-found");
        assertThat(lastPage("https://dcis.example.invalid/dcis/missions?%6Eotice=x&q=b"))
                .isEqualTo("/missions?q=b&notice=not-found");
    }

    @Test
    void thePathIsNormalisedAndStaysBelowTheContextPath() {
        assertThat(lastPage("https://dcis.example.invalid/dcis/missions/../briefings"))
                .isEqualTo("/briefings?notice=not-found");
        assertThat(lastPage("https://dcis.example.invalid/dcis/../other/missions")).isNull();
    }

    @Test
    void thePortOfTheRequestDecides() {
        MockHttpServletRequest plain = request("http://dcis.example.invalid/dcis/missions");
        plain.setScheme("http");
        plain.setServerPort(80);
        assertThat(LastPage.withNotice(plain, Notice.NOT_FOUND)).contains("/missions?notice=not-found");

        MockHttpServletRequest local = request("http://dcis.example.invalid:8080/dcis/missions");
        local.setScheme("http");
        local.setServerPort(8080);
        assertThat(LastPage.withNotice(local, Notice.NOT_FOUND)).contains("/missions?notice=not-found");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        // another site, another scheme, another port, user information, no host
        "https://evil.example.invalid/dcis/missions",
        "http://dcis.example.invalid/dcis/missions",
        "https://dcis.example.invalid:8443/dcis/missions",
        "https://user@dcis.example.invalid/dcis/missions",
        "https:///dcis/missions",
        // no absolute http(s) URL
        "/dcis/missions",
        "//evil.example.invalid/dcis/missions",
        "javascript:alert(1)",
        "ftp://dcis.example.invalid/dcis/missions",
        "not a url",
        // outside the context path, protocol-relative inside, or no path at all
        "https://dcis.example.invalid/other/missions",
        "https://dcis.example.invalid/dcis//evil.example.invalid",
        "https://dcis.example.invalid",
        // no page of the UI
        "https://dcis.example.invalid/dcis/api/operative",
        "https://dcis.example.invalid/dcis/js/dcis.js",
        "https://dcis.example.invalid/dcis/login",
        // the failing page itself, with or without query
        "https://dcis.example.invalid" + FAILING,
        "https://dcis.example.invalid" + FAILING + "?notice=not-found"
    })
    void aRefererThatIsNoPageOfThisSiteOrTheFailingPageCountsNot(final String referer) {
        assertThat(lastPage(referer)).isNull();
    }

    @Test
    void aRequestWithoutRefererHasNoLastPage() {
        assertThat(lastPage(null)).isNull();
    }
}
