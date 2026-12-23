/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.web.savedrequest.RequestCache;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The request that a login returns to: only a GET request of a page of the UI, never a fragment of HTMX, a form
 * submission, or a static resource.
 */
class DcisSecurityConfigTest {
    private final RequestCache cache = DcisSecurityConfig.savedPages();

    private boolean saved(final MockHttpServletRequest request) {
        MockHttpServletResponse response = new MockHttpServletResponse();
        cache.saveRequest(request, response);
        return request.getSession(false) != null
                && request.getSession(false).getAttribute("SPRING_SECURITY_SAVED_REQUEST") != null;
    }

    @Test
    void onlyAPageRequestedWithGetIsSaved() {
        assertThat(saved(new MockHttpServletRequest("GET", "/briefings"))).isTrue();
        assertThat(saved(new MockHttpServletRequest("POST", "/briefings/new"))).isFalse();
        assertThat(saved(new MockHttpServletRequest("GET", "/css/missing.css"))).isFalse();

        MockHttpServletRequest fragment = new MockHttpServletRequest("GET", "/operative/x/briefings");
        fragment.addHeader("HX-Request", "true");
        assertThat(saved(fragment)).isFalse();
    }
}
