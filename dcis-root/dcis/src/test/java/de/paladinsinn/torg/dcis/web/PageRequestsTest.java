/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The pages of the UI, told apart from the REST API, the actuator, Spring Security, static resources, and file names.
 */
class PageRequestsTest {
    private static MockHttpServletRequest request(final String contextPath, final String path) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", contextPath + path);
        request.setContextPath(contextPath);
        return request;
    }

    @Test
    void pagesOfTheUiArePages() {
        for (String path : new String[] {"/", "/operative", "/briefings/x/history", "/no-such-page", "/apis",
            "/user-profile/me"}) {
            assertThat(PageRequests.isPage(request("", path))).as(path).isTrue();
            assertThat(PageRequests.isPage(request("/dcis", path))).as("/dcis" + path).isTrue();
        }
    }

    @Test
    void theApiTheActuatorSpringSecurityAndStaticResourcesAreNoPages() {
        for (String path : new String[] {"/api", "/api/operative/x", "/actuator/health", "/swagger-ui/index",
            "/v3/api-docs", "/images/x", "/webjars/bootstrap/x", "/themes/dcis/x", "/torg/flags/de",
            "/js/dcis", "/css/x", "/error", "/oauth2/authorization/sso", "/login/oauth2/code/sso", "/logout",
            "/favicon.ico", "/operative/robots.txt"}) {
            assertThat(PageRequests.isPage(request("", path))).as(path).isFalse();
            assertThat(PageRequests.isPage(request("/dcis", path))).as("/dcis" + path).isFalse();
        }
    }

    @Test
    void aPathBelowTheContextPathIsJudgedLikeARequest() {
        assertThat(PageRequests.isPagePath("/briefings")).isTrue();
        assertThat(PageRequests.isPagePath("/")).isTrue();
        assertThat(PageRequests.isPagePath("/api/operative")).isFalse();
        assertThat(PageRequests.isPagePath("/js/dcis.js")).isFalse();
    }

    @Test
    void htmxRequestsCarryTheirHeader() {
        MockHttpServletRequest request = request("", "/");
        assertThat(PageRequests.isHtmx(request)).isFalse();

        request.addHeader("HX-Request", "true");
        assertThat(PageRequests.isHtmx(request)).isTrue();
    }
}
